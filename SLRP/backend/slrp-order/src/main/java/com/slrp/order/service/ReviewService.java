package com.slrp.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.slrp.api.client.UserClient;
import com.slrp.api.dto.UserDTO;
import com.slrp.common.enums.OrderStatus;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import com.slrp.order.dto.ReviewCreateDTO;
import com.slrp.order.dto.ReviewFollowUpDTO;
import com.slrp.order.dto.ReviewUpdateDTO;
import com.slrp.order.dto.ReviewVO;
import com.slrp.order.entity.Order;
import com.slrp.order.entity.Review;
import com.slrp.order.mapper.OrderMapper;
import com.slrp.order.mapper.ReviewMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 评价。
 *
 * <p><b>一单一评靠数据库唯一索引兜底</b>：不只是代码里查一次「是否已评价」——
 * 用户连点提交时两次请求都能通过查询，唯一索引 {@code uk_order_id} 会让第二次插入失败，
 * 这里捕获 {@link DuplicateKeyException} 转成友好提示。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewMapper reviewMapper;
    private final OrderMapper orderMapper;
    private final OrderService orderService;
    private final UserClient userClient;
    private final LocalMessageService localMessageService;
    private final OrderNotifyHelper notifyHelper;

    /** 评价发出后多少天内允许修改/追评 */
    public static final int EDIT_WINDOW_DAYS = 30;
    /** 一条评价最多修改几次 */
    public static final int MAX_EDIT_COUNT = 3;

    /**
     * 提交评价。
     * <p>评价成功后订单状态流转为「已评价」，同时通知场馆服务更新项目评分
     * （评分用 SQL 里的滚动平均计算，不是把全部评价拉出来算，避免数据量大后变慢）。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public ReviewVO create(Long userId, ReviewCreateDTO dto) {
        Order order = orderService.requireOrder(dto.getOrderId());
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.ORDER_NOT_OWNER);
        }
        if (OrderStatus.of(order.getStatus()) == OrderStatus.REVIEWED) {
            throw new BizException(ResultCode.REVIEW_ALREADY_EXISTS);
        }
        if (OrderStatus.of(order.getStatus()) != OrderStatus.FINISHED) {
            throw new BizException(ResultCode.REVIEW_NOT_ALLOWED,
                    "订单状态为「" + OrderStatusHelper.text(order.getStatus()) + "」，到场核销后才能评价");
        }

        Long exists = reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getOrderId, order.getId()));
        if (exists > 0) {
            throw new BizException(ResultCode.REVIEW_ALREADY_EXISTS);
        }

        Review review = new Review();
        review.setOrderId(order.getId());
        review.setOrderNo(order.getOrderNo());
        review.setUserId(userId);
        review.setVenueId(order.getVenueId());
        review.setActivityId(order.getActivityId());
        review.setRating(dto.getRating());
        review.setContent(dto.getContent());
        review.setImages(dto.getImages());
        review.setAnonymous(Boolean.TRUE.equals(dto.getAnonymous()) ? 1 : 0);
        review.setStatus(1);

        // 昵称头像做快照：用户改昵称后，历史评价仍显示当时的名字（更符合直觉）
        UserDTO user = fetchUser(userId);
        if (user != null) {
            review.setUserNickname(user.getUsername());
            review.setUserAvatar(user.getAvatar());
        }

        try {
            reviewMapper.insert(review);
        } catch (DuplicateKeyException e) {
            throw new BizException(ResultCode.REVIEW_ALREADY_EXISTS);
        }

        // 订单 已完成(3) → 已评价(4)
        orderMapper.markReviewed(order.getId());

        // 通知场馆服务更新项目评分：走本地消息表而不是同步 Feign 调用。
        // 评价是用户完成动作，不该因为 venue-service 短暂不可用就整体失败回滚；
        // 评分晚几秒生效对用户无感，最终一致即可。
        localMessageService.enqueue(LocalMessageService.BIZ_REVIEW_CREATED, order.getOrderNo(),
                "{\"activityId\":" + order.getActivityId() + ",\"score\":" + dto.getRating() + "}");

        log.info("评价成功 orderNo={} rating={}", order.getOrderNo(), dto.getRating());
        return toVO(review, order);
    }

    /**
     * 修改已发布的评价。
     *
     * <p><b>为什么限制 30 天、最多 3 次</b>：评价是商家评分的依据，允许无限次随意改写
     * 会让刷分有可乘之机；但写错字、补充细节是真实需求，所以给一个有限窗口，
     * 且每次修改都记录 edit_count、last_edit_time 留痕。</p>
     *
     * <p><b>评分变更</b>：rating 改了要向场馆服务校准项目均分。这里走本地消息表
     * （与创建评价一致），投递失败不影响用户修改，最终一致即可。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public ReviewVO update(Long userId, Long reviewId, ReviewUpdateDTO dto) {
        Review review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BizException(ResultCode.NOT_FOUND, "评价不存在");
        }
        if (!review.getUserId().equals(userId)) {
            throw new BizException(ResultCode.FORBIDDEN, "只能修改自己的评价");
        }
        if (review.getStatus() == null || review.getStatus() != 1) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR, "评价已被平台隐藏，暂不可修改");
        }
        if (!withinEditWindow(review)) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR,
                    "评价发布超过 " + EDIT_WINDOW_DAYS + " 天，不可再修改");
        }
        int edited = review.getEditCount() == null ? 0 : review.getEditCount();
        if (edited >= MAX_EDIT_COUNT) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR,
                    "每条评价最多修改 " + MAX_EDIT_COUNT + " 次，已达上限");
        }

        int oldRating = review.getRating();
        // 条件更新：以「读到的 edit_count」作为版本号，并发修改时只有一个请求能命中，
        // 另一个 affected=0 → 10008 提示刷新重试，避免两个并发请求都突破 3 次上限。
        int newCount = edited + 1;
        com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Review> update =
                new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Review>()
                        .eq(Review::getId, reviewId)
                        .eq(Review::getUserId, userId)
                        .eq(Review::getStatus, 1)
                        .eq(Review::getEditCount, edited)
                        .set(Review::getRating, dto.getRating())
                        .set(Review::getContent, dto.getContent())
                        .set(Review::getImages, dto.getImages())
                        .set(Review::getAnonymous, Boolean.TRUE.equals(dto.getAnonymous()) ? 1 : 0)
                        .set(Review::getEditCount, newCount)
                        .set(Review::getLastEditTime, java.time.LocalDateTime.now());
        int affected = reviewMapper.update(null, update);
        if (affected == 0) {
            throw new BizException(ResultCode.DATA_CONFLICT, "评价已被修改，请刷新后重试");
        }

        if (dto.getRating() != oldRating) {
            localMessageService.enqueue(LocalMessageService.BIZ_REVIEW_UPDATED, review.getOrderNo(),
                    "{\"activityId\":" + review.getActivityId() + ",\"oldScore\":" + oldRating
                            + ",\"newScore\":" + dto.getRating() + "}");
        }
        log.info("修改评价成功 reviewId={} 第{}次修改 评分 {} -> {}", reviewId, edited + 1, oldRating, dto.getRating());
        return toVO(reviewMapper.selectById(reviewId));
    }

    /**
     * 追加评价（追评）。每条评价只能追评一次，且同样受发布后 30 天窗口限制。
     */
    @Transactional(rollbackFor = Exception.class)
    public ReviewVO followUp(Long userId, Long reviewId, ReviewFollowUpDTO dto) {
        Review review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BizException(ResultCode.NOT_FOUND, "评价不存在");
        }
        if (!review.getUserId().equals(userId)) {
            throw new BizException(ResultCode.FORBIDDEN, "只能追评自己的评价");
        }
        if (review.getStatus() == null || review.getStatus() != 1) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR, "评价已被平台隐藏，暂不可追评");
        }
        if (review.getFollowUp() != null && !review.getFollowUp().isBlank()) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR, "该评价已追评，不能重复追评");
        }
        if (!withinEditWindow(review)) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR,
                    "评价发布超过 " + EDIT_WINDOW_DAYS + " 天，不可再追评");
        }
        if (dto.getContent() == null || dto.getContent().isBlank()) {
            throw new BizException(ResultCode.PARAM_ERROR, "追评内容不能为空");
        }

        // 条件更新：只有「还没追评」的行才会被更新，并发追评时另一个请求 affected=0 → 10008，
        // 避免两个并发请求都写入追评（「每条评价只能追评一次」）。
        int affected = reviewMapper.update(null,
                new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Review>()
                        .eq(Review::getId, reviewId)
                        .eq(Review::getUserId, userId)
                        .eq(Review::getStatus, 1)
                        .and(w -> w.isNull(Review::getFollowUp).or().eq(Review::getFollowUp, ""))
                        .set(Review::getFollowUp, dto.getContent().trim())
                        .set(Review::getFollowUpImages, dto.getImages())
                        .set(Review::getFollowUpTime, java.time.LocalDateTime.now()));
        if (affected == 0) {
            throw new BizException(ResultCode.DATA_CONFLICT, "该评价已追评或已被修改，请刷新后重试");
        }
        log.info("追评成功 reviewId={}", reviewId);
        return toVO(reviewMapper.selectById(reviewId));
    }

    /** 评价是否仍在可修改/可追评期限内（按创建时间 + 30 天） */
    private boolean withinEditWindow(Review review) {
        if (review.getCreateTime() == null) {
            return true;
        }
        return review.getCreateTime().plusDays(EDIT_WINDOW_DAYS).isAfter(java.time.LocalDateTime.now());
    }

    private boolean canEdit(Review review) {
        if (review == null || review.getStatus() == null || review.getStatus() != 1) {
            return false;
        }
        if (!withinEditWindow(review)) {
            return false;
        }
        int edited = review.getEditCount() == null ? 0 : review.getEditCount();
        return edited < MAX_EDIT_COUNT;
    }

    private boolean canFollowUp(Review review) {
        if (review == null || review.getStatus() == null || review.getStatus() != 1) {
            return false;
        }
        if (review.getFollowUp() != null && !review.getFollowUp().isBlank()) {
            return false;
        }
        return withinEditWindow(review);
    }

    /**
     * 商家回复评价。
     *
     * <p><b>为什么要在 Service 里再判一次归属</b>：Controller 已经算出了可用门店集合，
     * 但回复这类写操作必须自己校验——只要有一处入口忘了传范围，商家就能回复别家的评价，
     * 也就是「谁都能在别人的项目下面挂一段话」，属于越权写。校验放在 Service
     * 意味着任何调用方都绕不过去。</p>
     *
     * @param reviewId     评价 ID
     * @param allowedVenueIds 允许操作的门店集合；null 表示不限（平台管理员）
     * @param reply        回复内容
     */
    @Transactional(rollbackFor = Exception.class)
    public ReviewVO reply(Long reviewId, java.util.Collection<Long> allowedVenueIds, String reply) {
        if (reply == null || reply.isBlank()) {
            throw new BizException(ResultCode.PARAM_ERROR, "回复内容不能为空");
        }
        if (reply.length() > 500) {
            throw new BizException(ResultCode.PARAM_ERROR, "回复内容不能超过 500 字");
        }
        Review review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BizException(ResultCode.NOT_FOUND, "评价不存在");
        }
        if (allowedVenueIds != null && !allowedVenueIds.contains(review.getVenueId())) {
            throw new BizException(ResultCode.FORBIDDEN, "无权回复其他门店的评价");
        }
        Review update = new Review();
        update.setId(reviewId);
        update.setReply(reply.trim());
        update.setReplyTime(java.time.LocalDateTime.now());
        reviewMapper.updateById(update);
        review.setReply(reply.trim());
        review.setReplyTime(update.getReplyTime());
        log.info("商家回复评价成功 reviewId={} venueId={}", reviewId, review.getVenueId());
        // 站内消息：商家回复了你的评价
        notifyHelper.notifyAfterCommit(review.getUserId(), "商家回复了你的评价",
                "你评价的项目「" + activityTitleOf(review) + "」收到商家回复：" + reply.trim(),
                "/order/" + review.getOrderId(), review.getOrderId());
        return toVO(review);
    }

    /** 评价所属项目名（取订单快照，避免跨服务查询）。 */
    private String activityTitleOf(Review review) {
        try {
            Order order = orderMapper.selectById(review.getOrderId());
            if (order != null && order.getActivityTitle() != null) {
                return order.getActivityTitle();
            }
        } catch (Exception e) {
            log.warn("查询评价所属项目失败 reviewId={}", review.getId(), e);
        }
        return "体验项目";
    }

    /**
     * 商家端：本店评价分页（可按项目、是否已回复筛选）。
     *
     * @param venueIds   允许查看的门店集合，空集合直接返回空页
     * @param activityId 可选，限定某个项目
     * @param replied    可选，true 只看已回复、false 只看待回复
     */
    public PageResult<ReviewVO> pageByVenuesAndReply(java.util.List<Long> venueIds, Long activityId,
                                                     Boolean replied, long pageNum, long pageSize) {
        if (venueIds == null || venueIds.isEmpty()) {
            return PageResult.empty(pageNum, pageSize);
        }
        LambdaQueryWrapper<Review> wrapper = new LambdaQueryWrapper<Review>()
                .in(Review::getVenueId, venueIds)
                .eq(activityId != null, Review::getActivityId, activityId);
        if (Boolean.TRUE.equals(replied)) {
            wrapper.isNotNull(Review::getReply);
        } else if (Boolean.FALSE.equals(replied)) {
            wrapper.isNull(Review::getReply);
        }
        wrapper.orderByDesc(Review::getId);
        Page<Review> page = reviewMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(),
                page.getRecords().stream().map(this::toVO).toList());
    }

    /**
     * 商家端：待回复数量（工作台角标）。
     */
    public long countPendingReply(java.util.List<Long> venueIds) {
        if (venueIds == null || venueIds.isEmpty()) {
            return 0L;
        }
        Long count = reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .in(Review::getVenueId, venueIds)
                .isNull(Review::getReply));
        return count == null ? 0L : count;
    }

    /**
     * 商家回复评价（按单一门店校验，保留给内部/其他调用方）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void reply(Long reviewId, Long venueId, String reply) {
        reply(reviewId, venueId == null ? null : java.util.List.of(venueId), reply);
    }

    /**
     * 项目评价列表（C 端详情页）。
     */
    public PageResult<ReviewVO> pageByActivity(Long activityId, long pageNum, long pageSize) {
        Page<Review> page = reviewMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Review>()
                        .eq(Review::getActivityId, activityId)
                        .eq(Review::getStatus, 1)
                        .orderByDesc(Review::getId));
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(),
                page.getRecords().stream().map(this::toVO).toList());
    }

    /**
     * 门店评价列表。
     */
    public PageResult<ReviewVO> pageByVenue(Long venueId, long pageNum, long pageSize) {
        Page<Review> page = reviewMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Review>()
                        .eq(Review::getVenueId, venueId)
                        .eq(Review::getStatus, 1)
                        .orderByDesc(Review::getId));
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(),
                page.getRecords().stream().map(this::toVO).toList());
    }

    /**
     * 用户自己的评价。
     */
    public List<ReviewVO> listByUser(Long userId) {
        return reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                        .eq(Review::getUserId, userId)
                        .orderByDesc(Review::getId))
                .stream().map(this::toVO).toList();
    }

    /**
     * 管理端：隐藏/恢复评价（处理恶意评价）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long reviewId, Integer status) {
        Review review = new Review();
        review.setId(reviewId);
        review.setStatus(status);
        reviewMapper.updateById(review);
    }

    /**
     * 管理端：评价分页（含隐藏的）。
     */
    public PageResult<ReviewVO> pageAll(Long venueId, Long activityId, Integer status,
                                        long pageNum, long pageSize) {
        Page<Review> page = reviewMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Review>()
                        .eq(venueId != null, Review::getVenueId, venueId)
                        .eq(activityId != null, Review::getActivityId, activityId)
                        .eq(status != null, Review::getStatus, status)
                        .orderByDesc(Review::getId));
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(),
                page.getRecords().stream().map(this::toVO).toList());
    }

    /**
     * 项目平均分与评价数（供场馆服务回写评分，或 C 端详情展示）。
     */
    public java.util.Map<String, Object> activityStat(Long activityId) {
        List<Review> all = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                .eq(Review::getActivityId, activityId)
                .eq(Review::getStatus, 1));
        double avg = all.stream().mapToInt(Review::getRating).average().orElse(0);
        return java.util.Map.of(
                "count", all.size(),
                "avgRating", Math.round(avg * 100) / 100.0);
    }

    private UserDTO fetchUser(Long userId) {
        try {
            Result<UserDTO> result = userClient.getById(userId);
            if (result != null && result.isSuccess()) {
                return result.getData();
            }
        } catch (Exception e) {
            log.warn("查询用户信息失败，评价昵称留空 userId={}", userId, e);
        }
        return null;
    }

    public ReviewVO toVO(Review review) {
        return toVO(review, null);
    }

    public ReviewVO toVO(Review review, Order order) {
        if (review == null) {
            return null;
        }
        ReviewVO vo = new ReviewVO();
        vo.setId(review.getId());
        vo.setOrderId(review.getOrderId());
        vo.setOrderNo(review.getOrderNo());
        vo.setUserId(review.getUserId());
        // 匿名评价对外隐藏昵称头像，但保留"匿名用户"占位，前端不用额外判空
        boolean anonymous = review.getAnonymous() != null && review.getAnonymous() == 1;
        vo.setUserNickname(anonymous ? "匿名用户" : review.getUserNickname());
        vo.setUserAvatar(anonymous ? null : review.getUserAvatar());
        vo.setVenueId(review.getVenueId());
        vo.setActivityId(review.getActivityId());
        vo.setRating(review.getRating());
        vo.setContent(review.getContent());
        vo.setImages(review.getImages());
        vo.setAnonymous(anonymous);
        vo.setReply(review.getReply());
        vo.setReplyTime(review.getReplyTime());
        vo.setStatus(review.getStatus());
        vo.setEditCount(review.getEditCount() == null ? 0 : review.getEditCount());
        vo.setLastEditTime(review.getLastEditTime());
        vo.setEditable(canEdit(review));
        vo.setCanFollowUp(canFollowUp(review));
        vo.setFollowUp(review.getFollowUp());
        vo.setFollowUpImages(review.getFollowUpImages());
        vo.setFollowUpTime(review.getFollowUpTime());
        vo.setCreateTime(review.getCreateTime());
        if (order != null) {
            vo.setActivityTitle(order.getActivityTitle());
            vo.setSessionDate(order.getSessionDate());
            vo.setStartTime(order.getStartTime());
            vo.setPeopleCount(order.getPeopleCount());
            vo.setPayAmount(order.getPayAmount());
        } else {
            Order o = orderMapper.selectById(review.getOrderId());
            if (o != null) {
                vo.setActivityTitle(o.getActivityTitle());
                vo.setSessionDate(o.getSessionDate());
                vo.setStartTime(o.getStartTime());
                vo.setPeopleCount(o.getPeopleCount());
                vo.setPayAmount(o.getPayAmount());
            }
        }
        return vo;
    }
}
