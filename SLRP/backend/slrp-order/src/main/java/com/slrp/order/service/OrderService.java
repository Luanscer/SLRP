package com.slrp.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.slrp.api.client.UserClient;
import com.slrp.api.client.VenueClient;
import com.slrp.api.dto.CouponDTO;
import com.slrp.api.dto.SessionDTO;
import com.slrp.api.dto.StockChangeDTO;
import com.slrp.api.dto.UserDTO;
import com.slrp.common.enums.OrderStatus;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import com.slrp.common.util.BizNoUtils;
import com.slrp.order.config.OrderProperties;
import com.slrp.order.dto.OrderCreateDTO;
import com.slrp.order.dto.OrderPreviewVO;
import com.slrp.order.dto.OrderQuery;
import com.slrp.order.dto.OrderVO;
import com.slrp.order.entity.Order;
import com.slrp.order.entity.OrderItem;
import com.slrp.order.entity.Refund;
import com.slrp.order.entity.Review;
import com.slrp.order.mapper.OrderItemMapper;
import com.slrp.order.mapper.OrderMapper;
import com.slrp.order.mapper.RefundMapper;
import com.slrp.order.mapper.ReviewMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单主流程。
 *
 * <p><b>下单的四个必须做对的点</b>：
 * <ol>
 *   <li><b>价格只信服务端</b>：单价取自场次快照，前端传什么金额都不看。</li>
 *   <li><b>库存用条件更新</b>：调用 venue-service 的
 *       {@code UPDATE ... WHERE remaining_seats >= count}，影响 0 行即名额不足，
 *       绝不「先查余额再扣」。</li>
 *   <li><b>扣库存与落单的补偿</b>：本地事务失败要回滚已扣的库存（远端已提交，不在同一事务）。</li>
 *   <li><b>支付截止时间</b>：下单即写 expire_time，由定时任务扫描超时取消，避免场次名额被
 *       恶意占位。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final RefundMapper refundMapper;
    private final ReviewMapper reviewMapper;
    private final VenueClient venueClient;
    private final UserClient userClient;
    private final LocalMessageService localMessageService;
    private final OrderProperties properties;
    private final OrderNotifyHelper notifyHelper;

    /* ==================== 下单前试算 ==================== */

    /**
     * 计算金额构成（不落库）。
     * <p>把「原价、会员折扣、券抵扣、实付」全部算给前端看，
     * 用户确认后再提交，减少「提交后才发现价格不对」的纠纷。</p>
     */
    public OrderPreviewVO preview(Long userId, Long sessionId, Integer peopleCount, Long userCouponId) {
        SessionDTO session = requireSession(sessionId);
        int people = peopleCount == null ? 1 : peopleCount;
        if (people < 1 || people > properties.getOrder().getMaxPeoplePerOrder()) {
            throw new BizException(ResultCode.PEOPLE_COUNT_INVALID,
                    "预约人数需在 1~" + properties.getOrder().getMaxPeoplePerOrder() + " 之间");
        }

        OrderPreviewVO vo = new OrderPreviewVO();
        vo.setSessionId(session.getId());
        vo.setActivityId(session.getActivityId());
        vo.setActivityTitle(session.getActivityTitle());
        vo.setVenueName(session.getVenueName());
        vo.setSessionDate(session.getSessionDate());
        vo.setStartTime(session.getStartTime());
        vo.setEndTime(session.getEndTime());
        vo.setPeopleCount(people);
        vo.setRemainingSeats(session.getRemainingSeats());
        vo.setUnitPrice(session.getPrice());
        vo.setBookable(Boolean.TRUE);

        String blockReason = checkBookable(session, people);
        if (blockReason != null) {
            vo.setBookable(Boolean.FALSE);
            vo.setBlockReason(blockReason);
        }

        BigDecimal total = session.getPrice().multiply(BigDecimal.valueOf(people))
                .setScale(2, RoundingMode.HALF_UP);
        vo.setTotalAmount(total);

        /* ---- 会员折扣 ---- */
        BigDecimal discountRate = BigDecimal.ONE;
        UserDTO user = fetchUser(userId);
        if (user != null && user.getDiscount() != null
                && user.getDiscount().signum() > 0
                && user.getDiscount().compareTo(BigDecimal.ONE) < 0) {
            discountRate = user.getDiscount();
        }
        vo.setMemberDiscount(discountRate);
        BigDecimal memberOff = total.subtract(total.multiply(discountRate).setScale(2, RoundingMode.HALF_UP))
                .setScale(2, RoundingMode.HALF_UP);
        vo.setMemberDiscountAmount(memberOff);

        BigDecimal afterMember = total.subtract(memberOff);

        /* ---- 优惠券 ---- */
        BigDecimal couponOff = BigDecimal.ZERO;
        if (userCouponId != null) {
            CouponDTO coupon = checkCoupon(userCouponId, userId, session.getVenueId(), afterMember);
            if (coupon != null) {
                couponOff = calcDiscount(coupon, afterMember);
                vo.setUserCouponId(userCouponId);
                vo.setCouponTitle(coupon.getTitle());
            }
        }
        vo.setCouponDiscountAmount(couponOff);

        BigDecimal discountTotal = memberOff.add(couponOff);
        // 优惠不能超过订单金额，否则会出现负数实付
        if (discountTotal.compareTo(total) > 0) {
            discountTotal = total;
        }
        vo.setDiscountAmount(discountTotal);
        vo.setPayAmount(total.subtract(discountTotal).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));

        // 退改说明从场馆服务取，保证与规则配置一致
        vo.setRefundRuleText(fetchRefundRuleText(session));
        return vo;
    }

    /* ==================== 下单 ==================== */

    /**
     * 创建订单。
     *
     * <p>执行顺序刻意如此：<b>先扣库存、再落单</b>。反过来（先落单再扣库存）
     * 若扣减失败还得回滚订单，而订单号已生成、可能已被前端拿到，补偿更麻烦。
     * 现在的写法失败只需归还库存（幂等操作，重试安全）。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderVO create(Long userId, OrderCreateDTO dto) {
        SessionDTO session = requireSession(dto.getSessionId());
        int people = dto.getPeopleCount() == null ? 1 : dto.getPeopleCount();

        if (people > properties.getOrder().getMaxPeoplePerOrder()) {
            throw new BizException(ResultCode.PEOPLE_COUNT_INVALID,
                    "单笔最多预约 " + properties.getOrder().getMaxPeoplePerOrder() + " 人");
        }

        String blockReason = checkBookable(session, people);
        if (blockReason != null) {
            throw new BizException(ResultCode.SESSION_FULL, blockReason);
        }

        // 同一用户对同一场次不允许重复下单（待支付状态除外，待支付可继续支付）
        int exists = orderMapper.countUserActiveBySession(session.getId(), userId);
        if (exists > 0) {
            throw new BizException(ResultCode.DATA_CONFLICT, "您已预约过该场次，请勿重复下单");
        }

        /* ---- 1. 算价（服务端权威） ---- */
        BigDecimal unitPrice = session.getPrice();
        BigDecimal totalAmount = unitPrice.multiply(BigDecimal.valueOf(people))
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal memberOff = BigDecimal.ZERO;
        UserDTO user = fetchUser(userId);
        if (user != null && user.getDiscount() != null
                && user.getDiscount().signum() > 0
                && user.getDiscount().compareTo(BigDecimal.ONE) < 0) {
            memberOff = totalAmount
                    .subtract(totalAmount.multiply(user.getDiscount()).setScale(2, RoundingMode.HALF_UP))
                    .setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal afterMember = totalAmount.subtract(memberOff);

        BigDecimal couponOff = BigDecimal.ZERO;
        CouponDTO coupon = null;
        if (dto.getUserCouponId() != null) {
            coupon = checkCoupon(dto.getUserCouponId(), userId, session.getVenueId(), afterMember);
            if (coupon != null) {
                couponOff = calcDiscount(coupon, afterMember);
            }
        }

        BigDecimal discountAmount = memberOff.add(couponOff);
        if (discountAmount.compareTo(totalAmount) > 0) {
            discountAmount = totalAmount;
        }
        BigDecimal payAmount = totalAmount.subtract(discountAmount).max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);

        String orderNo = BizNoUtils.orderNo();

        /* ---- 2. 扣库存（远端条件更新，防超卖的核心） ---- */
        boolean deducted = deductStock(session.getId(), people, orderNo, unitPrice);
        if (!deducted) {
            throw new BizException(ResultCode.SESSION_FULL, "该场次名额不足，请选择其他场次");
        }

        try {
            /* ---- 3. 落单 ---- */
            LocalDateTime now = LocalDateTime.now();
            Order order = new Order();
            order.setOrderNo(orderNo);
            order.setUserId(userId);
            order.setVenueId(session.getVenueId());
            order.setActivityId(session.getActivityId());
            order.setSessionId(session.getId());
            order.setActivityTitle(session.getActivityTitle());
            order.setVenueName(session.getVenueName());
            order.setSessionDate(session.getSessionDate());
            order.setStartTime(session.getStartTime());
            order.setEndTime(session.getEndTime());
            order.setPeopleCount(people);
            order.setUnitPrice(unitPrice);
            order.setTotalAmount(totalAmount);
            order.setDiscountAmount(discountAmount);
            order.setPayAmount(payAmount);
            order.setCouponId(dto.getUserCouponId());
            order.setStatus(OrderStatus.UNPAID.getCode());
            order.setContactName(dto.getContactName());
            order.setContactPhone(dto.getContactPhone());
            order.setRemark(dto.getRemark());
            order.setVerifyCode(BizNoUtils.verifyCode());
            order.setExpireTime(now.plusMinutes(properties.getOrder().getPayTimeoutMinutes()));
            orderMapper.insert(order);

            /* ---- 4. 明细 ---- */
            OrderItem item = new OrderItem();
            item.setOrderId(order.getId());
            item.setOrderNo(orderNo);
            item.setActivityId(session.getActivityId());
            item.setSessionId(session.getId());
            item.setItemName(session.getActivityTitle());
            item.setPeopleCount(people);
            item.setUnitPrice(unitPrice);
            item.setAmount(totalAmount);
            orderItemMapper.insert(item);

            /* ---- 5. 核销优惠券（同步，因为要保证券不被重复使用） ---- */
            if (coupon != null) {
                Result<Boolean> used = userClient.useCoupon(dto.getUserCouponId(), userId, orderNo);
                if (used == null || !used.isSuccess()) {
                    // 券核销失败要整单回滚，否则用户白拿优惠
                    throw new BizException(ResultCode.DATA_CONFLICT,
                            "优惠券使用失败：" + (used == null ? "服务无响应" : used.getMessage()));
                }
            }

            log.info("下单成功 orderNo={} userId={} sessionId={} people={} payAmount={}",
                    orderNo, userId, session.getId(), people, payAmount);
            return toVO(order);
        } catch (RuntimeException e) {
            // 本地事务即将回滚，但远端库存已扣，必须补偿归还
            log.warn("下单失败，回滚场次库存 orderNo={} sessionId={} people={}",
                    orderNo, session.getId(), people, e);
            rollbackStockQuietly(session.getId(), people, orderNo, unitPrice);
            throw e;
        }
    }

    /* ==================== 查询 ==================== */

    public PageResult<OrderVO> pageByUser(Long userId, OrderQuery query) {
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, userId)
                .eq(query.getStatus() != null, Order::getStatus, query.getStatus())
                .in(Boolean.TRUE.equals(query.getOngoing()), Order::getStatus,
                        List.of(OrderStatus.UNPAID.getCode(), OrderStatus.PAID.getCode()))
                .eq(query.getVenueId() != null, Order::getVenueId, query.getVenueId())
                .eq(query.getActivityId() != null, Order::getActivityId, query.getActivityId())
                .and(query.getKeyword() != null && !query.getKeyword().isBlank(),
                        w -> w.like(Order::getActivityTitle, query.getKeyword())
                                .or().like(Order::getOrderNo, query.getKeyword()))
                .ge(query.getDateFrom() != null, Order::getSessionDate, query.getDateFrom())
                .le(query.getDateTo() != null, Order::getSessionDate, query.getDateTo())
                .orderByDesc(Order::getId);

        Page<Order> page = orderMapper.selectPage(
                new Page<>(query.resolvePageNum(), query.resolvePageSize()), wrapper);
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(),
                page.getRecords().stream().map(this::toVO).toList());
    }

    /**
     * 详情查询，带归属校验：只能看自己的订单（管理员另行放行）。
     */
    public OrderVO detail(Long orderId, Long userId, boolean admin) {
        Order order = requireOrder(orderId);
        if (!admin && !order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.ORDER_NOT_OWNER);
        }
        return toVO(order);
    }

    public Order requireOrder(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND);
        }
        return order;
    }

    public Order requireByOrderNo(String orderNo) {
        Order order = orderMapper.selectOne(new LambdaQueryWrapper<Order>()
                .eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND);
        }
        return order;
    }

    public Order requireByVerifyCode(String verifyCode) {
        Order order = orderMapper.selectOne(new LambdaQueryWrapper<Order>()
                .eq(Order::getVerifyCode, verifyCode));
        if (order == null) {
            throw new BizException(ResultCode.VERIFY_CODE_INVALID, "核销码无效，请核对后重试");
        }
        return order;
    }

    /* ==================== 取消 / 超时 ==================== */

    /**
     * 用户主动取消（仅待支付可取消）。
     * <p>取消必须归还库存，否则名额被占死。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long orderId, Long userId, boolean admin, String reason) {
        Order order = requireOrder(orderId);
        if (!admin && !order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.ORDER_NOT_OWNER);
        }
        if (!OrderStatusHelper.cancellable(order.getStatus())) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR, "当前状态不支持取消");
        }
        int affected = orderMapper.markCancelled(orderId, LocalDateTime.now(),
                reason == null || reason.isBlank() ? "用户主动取消" : reason);
        if (affected == 0) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR, "订单状态已变更，请刷新后重试");
        }
        // 归还库存（同步，避免名额悬空）
        rollbackStockQuietly(order.getSessionId(), order.getPeopleCount(), order.getOrderNo(),
                order.getUnitPrice());
        // 退回优惠券走异步消息（失败可由补偿任务重试）
        if (order.getCouponId() != null) {
            localMessageService.enqueue(LocalMessageService.BIZ_ORDER_CANCELLED, order.getOrderNo(),
                    payloadOf(order, "userCouponId", String.valueOf(order.getCouponId())));
        }
        log.info("订单已取消 orderNo={} reason={}", order.getOrderNo(), reason);
        // 站内消息：订单取消（与是否退回优惠券无关，无条件发送）
        notifyHelper.notifyAfterCommit(order.getUserId(), "订单已取消",
                "订单 " + order.getOrderNo() + " 已取消，项目「" + order.getActivityTitle()
                        + "」，原因：" + (reason == null || reason.isBlank() ? "用户主动取消" : reason) + "。"
                        + "如为待支付订单，名额已释放，无需处理。",
                "/order/" + order.getId(), order.getId());
    }

    /**
     * 超时未支付自动取消（定时任务调用）。
     *
     * @return 本批处理条数
     */
    @Transactional(rollbackFor = Exception.class)
    public int cancelExpired() {
        List<Order> expired = orderMapper.listExpiredUnpaid(LocalDateTime.now(), 100);
        if (expired.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (Order order : expired) {
            int affected = orderMapper.markCancelled(order.getId(), LocalDateTime.now(),
                    "支付超时，系统自动取消");
            if (affected > 0) {
                // 条件更新成功才归还库存，避免重复归还导致库存虚增
                rollbackStockQuietly(order.getSessionId(), order.getPeopleCount(),
                        order.getOrderNo(), order.getUnitPrice());
                if (order.getCouponId() != null) {
                    localMessageService.enqueue(LocalMessageService.BIZ_ORDER_CANCELLED,
                            order.getOrderNo(),
                            payloadOf(order, "userCouponId", String.valueOf(order.getCouponId())));
                }
                count++;
                log.info("超时取消订单 orderNo={}", order.getOrderNo());
                // 站内消息：超时取消
                notifyHelper.notifyAfterCommit(order.getUserId(), "订单已超时取消",
                        "订单 " + order.getOrderNo() + " 超过支付时限未支付，已自动取消，名额已释放。"
                                + "如需预约请重新下单。",
                        "/order/" + order.getId(), order.getId());
            }
        }
        return count;
    }

    /* ==================== 管理端 ==================== */

    public PageResult<OrderVO> pageAll(OrderQuery query, Long venueId) {
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(venueId != null, Order::getVenueId, venueId)
                .eq(query.getStatus() != null, Order::getStatus, query.getStatus())
                .eq(query.getVenueId() != null, Order::getVenueId, query.getVenueId())
                .eq(query.getActivityId() != null, Order::getActivityId, query.getActivityId())
                .eq(query.getContactPhone() != null && !query.getContactPhone().isBlank(),
                        Order::getContactPhone, query.getContactPhone())
                .and(query.getKeyword() != null && !query.getKeyword().isBlank(),
                        w -> w.like(Order::getActivityTitle, query.getKeyword())
                                .or().like(Order::getOrderNo, query.getKeyword())
                                .or().like(Order::getContactName, query.getKeyword()))
                .ge(query.getDateFrom() != null, Order::getSessionDate, query.getDateFrom())
                .le(query.getDateTo() != null, Order::getSessionDate, query.getDateTo())
                .orderByDesc(Order::getId);

        Page<Order> page = orderMapper.selectPage(
                new Page<>(query.resolvePageNum(), query.resolvePageSize()), wrapper);
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(),
                page.getRecords().stream().map(this::toVO).toList());
    }

    /**
     * 按门店集合分页（商家后台：一个商家可能有多家门店）。
     */
    public PageResult<OrderVO> pageAllInVenues(OrderQuery query, List<Long> venueIds) {
        if (venueIds == null || venueIds.isEmpty()) {
            return PageResult.empty(query.resolvePageNum(), query.resolvePageSize());
        }
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .in(Order::getVenueId, venueIds)
                .eq(query.getStatus() != null, Order::getStatus, query.getStatus())
                .eq(query.getActivityId() != null, Order::getActivityId, query.getActivityId())
                .eq(query.getContactPhone() != null && !query.getContactPhone().isBlank(),
                        Order::getContactPhone, query.getContactPhone())
                .and(query.getKeyword() != null && !query.getKeyword().isBlank(),
                        w -> w.like(Order::getActivityTitle, query.getKeyword())
                                .or().like(Order::getOrderNo, query.getKeyword())
                                .or().like(Order::getContactName, query.getKeyword()))
                .ge(query.getDateFrom() != null, Order::getSessionDate, query.getDateFrom())
                .le(query.getDateTo() != null, Order::getSessionDate, query.getDateTo())
                .orderByDesc(Order::getId);

        Page<Order> page = orderMapper.selectPage(
                new Page<>(query.resolvePageNum(), query.resolvePageSize()), wrapper);
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(),
                page.getRecords().stream().map(this::toVO).toList());
    }

    /**
     * 商家经营看板。
     * <p>全部用 count 汇总，不把订单列表拉进内存——门店订单量上万时列表聚合会直接 OOM。</p>
     */
    public java.util.Map<String, Object> merchantOverview(List<Long> venueIds) {
        java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
        if (venueIds == null || venueIds.isEmpty()) {
            map.put("todayOrders", 0);
            map.put("pendingVerify", 0);
            map.put("paidOrders", 0);
            map.put("refundingOrders", 0);
            map.put("totalAmount", java.math.BigDecimal.ZERO);
            map.put("todayAmount", java.math.BigDecimal.ZERO);
            return map;
        }
        LocalDate today = LocalDate.now();

        map.put("todayOrders", orderMapper.selectCount(scope(venueIds)
                .eq(Order::getSessionDate, today)));
        map.put("pendingVerify", orderMapper.selectCount(scope(venueIds)
                .eq(Order::getStatus, OrderStatus.PAID.getCode())));
        map.put("paidOrders", orderMapper.selectCount(scope(venueIds)
                .in(Order::getStatus, List.of(1, 3, 4))));
        map.put("refundingOrders", orderMapper.selectCount(scope(venueIds)
                .eq(Order::getStatus, OrderStatus.REFUNDING.getCode())));
        map.put("totalAmount", orderMapper.sumPayAmountByVenues(venueIds, null, null));
        map.put("todayAmount", orderMapper.sumPayAmountByVenues(venueIds,
                today.atStartOfDay(), today.plusDays(1).atStartOfDay()));
        return map;
    }

    /** 每次新建 wrapper：Wrapper 对象带内部状态，复用会污染条件。 */
    private LambdaQueryWrapper<Order> scope(List<Long> venueIds) {
        return new LambdaQueryWrapper<Order>().in(Order::getVenueId, venueIds);
    }

    /**
     * 场次下未完成订单数（供场馆服务关闭场次前校验）。
     */
    public Long countActiveBySession(Long sessionId) {
        return orderMapper.selectCount(new LambdaQueryWrapper<Order>()
                .eq(Order::getSessionId, sessionId)
                .in(Order::getStatus, List.of(0, 1, 3, 4, 5)));
    }

    /**
     * 项目下未完成订单数（供场馆服务下架项目前校验）。
     */
    public Long countActiveByActivity(Long activityId) {
        return orderMapper.selectCount(new LambdaQueryWrapper<Order>()
                .eq(Order::getActivityId, activityId)
                .in(Order::getStatus, List.of(0, 1, 3, 4, 5)));
    }

    /**
     * 统计该用户是否存在进行中的订单（待支付 / 待使用 / 退款中）。
     * <p>账号注销前调用：还有进行中的订单意味着交易尚未了结（可能待支付占着名额，
     * 或已付款的订单需要退款/核销），此时注销会让资金和库存都不好处理，必须拒绝。</p>
     */
    public Long countActiveByUser(Long userId) {
        return orderMapper.selectCount(new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, userId)
                .in(Order::getStatus, List.of(0, 1, 5)));
    }

    /**
     * 账号注销后的订单侧匿名化：抹掉用户填写的联系人与评价上的昵称头像。
     *
     * <p>订单、支付、退款记录本身必须保留完整（财务凭证与对账需要，不能物理删除），
     * 但对用户而言「原数据已消失」——不再有任何能定位到该自然人的信息。
     * 用户名下的进行中订单在用户服务侧已被拦截，所以这里只处理已完成/已取消
     * 的历史订单，匿名化不影响任何业务流程。</p>
     *
     * @return 处理的行数（订单表 + 评价表），仅作日志与返回用
     */
    public Integer anonymizeUser(Long userId) {
        if (userId == null) {
            return 0;
        }
        // 订单：联系人姓名与手机号替换为统一占位值（列长度远大于该值，无需截断）
        int orderRows = orderMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Order>()
                .eq(Order::getUserId, userId)
                .set(Order::getContactName, "已注销用户")
                .set(Order::getContactPhone, "已注销"));

        // 评价：昵称与头像清空，评价内容保留（属于商家/平台的历史评分，不含直接身份信息）
        int reviewRows = reviewMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Review>()
                .eq(Review::getUserId, userId)
                .set(Review::getUserNickname, "已注销用户")
                .set(Review::getUserAvatar, ""));

        log.info("账号注销匿名化订单数据 userId={} orderRows={} reviewRows={}", userId, orderRows, reviewRows);
        return orderRows + reviewRows;
    }

    /**
     * 平台经营数据总览（管理端首页）。
     */
    public java.util.Map<String, Object> overview(LocalDateTime from, LocalDateTime to) {
        java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
        // 统计口径与趋势图保持一致：都限定在 [from, to] 区间内，
        // 否则会出现「顶部累计 1313 元，下面 30 天曲线加起来只有 200 元」的自相矛盾
        java.util.function.Consumer<com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Order>> range =
                w -> w.ge(from != null, Order::getCreateTime, from).le(to != null, Order::getCreateTime, to);

        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Order> wTotal =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        range.accept(wTotal);
        long totalOrders = orderMapper.selectCount(wTotal);

        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Order> wPaid =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        wPaid.in(Order::getStatus, List.of(1, 3, 4));
        range.accept(wPaid);
        long paidOrders = orderMapper.selectCount(wPaid);

        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Order> wRefunding =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        wRefunding.eq(Order::getStatus, OrderStatus.REFUNDING.getCode());
        range.accept(wRefunding);
        long refundingOrders = orderMapper.selectCount(wRefunding);

        map.put("totalOrders", totalOrders);
        map.put("paidOrders", paidOrders);
        map.put("refundingOrders", refundingOrders);
        // 成交额用 SQL 聚合，避免把整表拉进内存
        map.put("totalAmount", orderMapper.sumPayAmount(null, null));

        // 按日成交额趋势：SQL 只返回「有成交的日期」，缺的日期在 Java 里补 0，
        // 否则前端折线会把 12-11 和 12-15 直接连起来，看起来像连续四天都有单
        java.util.Map<String, BigDecimal> byDate = new java.util.LinkedHashMap<>();
        for (java.util.Map<String, Object> row : orderMapper.sumPayAmountByDay(from, to)) {
            Object d = row.get("stat_date");
            Object a = row.get("amount");
            if (d == null) {
                continue;
            }
            byDate.put(String.valueOf(d), a == null ? BigDecimal.ZERO : new BigDecimal(String.valueOf(a)));
        }
        List<java.util.Map<String, Object>> trend = new java.util.ArrayList<>();
        LocalDate start = from != null ? from.toLocalDate() : LocalDate.now().minusDays(29);
        LocalDate end = to != null ? to.toLocalDate() : LocalDate.now();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            java.util.Map<String, Object> point = new java.util.LinkedHashMap<>();
            point.put("date", d.toString());
            point.put("amount", byDate.getOrDefault(d.toString(), BigDecimal.ZERO));
            trend.add(point);
        }
        map.put("trend", trend);
        return map;
    }

    /* ==================== 内部工具 ==================== */

    /**
     * 校验场次是否可约，返回 null 表示可约，否则返回不可约原因。
     * <p>把「为什么不能约」讲清楚："名额不足"和"场次已开始"对用户的处理动作完全不同。</p>
     */
    private String checkBookable(SessionDTO session, int people) {
        int status = session.getStatus() == null ? 1 : session.getStatus();
        if (status == 2) {
            return "该场次已约满";
        }
        if (status == 3) {
            return "该场次已停止预约";
        }
        if (status == 4) {
            return "该场次已结束";
        }
        // 仅支持预约可订窗口（含今天共 14 天）内的场次；与 venue 服务的日历分段保持一致
        if (session.getSessionDate() != null
                && session.getSessionDate().isAfter(java.time.LocalDate.now()
                        .plusDays(com.slrp.common.constant.CommonConstants.BOOKING_WINDOW_DAYS - 1L))) {
            return "仅支持预约 " + com.slrp.common.constant.CommonConstants.BOOKING_WINDOW_DAYS + " 天内的场次";
        }
        LocalDateTime start = session.resolveStartDateTime();
        // 距开场恰好 30 分整也不可约（与 SessionService 的判断口径一致）
        if (start != null && !LocalDateTime.now().plusMinutes(30).isBefore(start)) {
            return "距开场不足 30 分钟，已停止预约";
        }
        int remaining = session.getRemainingSeats() == null ? 0 : session.getRemainingSeats();
        if (remaining < people) {
            return "仅剩 " + remaining + " 个名额，无法满足 " + people + " 人";
        }
        return null;
    }

    private SessionDTO requireSession(Long sessionId) {
        Result<SessionDTO> result = venueClient.getSession(sessionId);
        if (result == null || !result.isSuccess() || result.getData() == null) {
            throw new BizException(ResultCode.SESSION_NOT_FOUND,
                    result == null ? "场馆服务无响应" : result.getMessage());
        }
        return result.getData();
    }

    private UserDTO fetchUser(Long userId) {
        try {
            Result<UserDTO> result = userClient.getById(userId);
            if (result != null && result.isSuccess()) {
                return result.getData();
            }
        } catch (Exception e) {
            // 用户服务不可用不应阻断下单，会员折扣按无折扣处理（用户最多多付一点，不会算错）
            log.warn("查询用户信息失败，跳过会员折扣 userId={}", userId, e);
        }
        return null;
    }

    private CouponDTO checkCoupon(Long userCouponId, Long userId, Long venueId, BigDecimal amount) {
        Result<CouponDTO> result = userClient.checkCoupon(userCouponId, userId, venueId, amount);
        if (result == null || !result.isSuccess()) {
            throw new BizException(ResultCode.COUPON_NOT_AVAILABLE,
                    result == null ? "用户服务无响应" : result.getMessage());
        }
        return result.getData();
    }

    /**
     * 计算券抵扣额。满减与折扣两种券型分开算，且抵扣不超过订单金额。
     */
    private BigDecimal calcDiscount(CouponDTO coupon, BigDecimal amount) {
        BigDecimal off;
        if (coupon.getType() != null && coupon.getType() == 2) {
            // 折扣券：value=0.85 → 减 15%
            BigDecimal rate = coupon.getValue() == null ? BigDecimal.ONE : coupon.getValue();
            off = amount.multiply(BigDecimal.ONE.subtract(rate)).setScale(2, RoundingMode.HALF_UP);
        } else {
            off = coupon.getValue() == null ? BigDecimal.ZERO : coupon.getValue();
        }
        if (off.signum() < 0) {
            off = BigDecimal.ZERO;
        }
        return off.min(amount).setScale(2, RoundingMode.HALF_UP);
    }

    private boolean deductStock(Long sessionId, int count, String orderNo, BigDecimal price) {
        try {
            Result<Boolean> result = venueClient.deductStock(StockChangeDTO.builder()
                    .sessionId(sessionId)
                    .count(count)
                    .orderNo(orderNo)
                    .rollback(Boolean.FALSE)
                    .price(price)
                    .build());
            if (result == null || !result.isSuccess()) {
                throw new BizException(ResultCode.SESSION_FULL,
                        result == null ? "场馆服务无响应" : result.getMessage());
            }
            return Boolean.TRUE.equals(result.getData());
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("扣减库存调用失败 sessionId={} count={}", sessionId, count, e);
            throw new BizException(ResultCode.SYSTEM_ERROR, "场次库存扣减失败，请稍后重试");
        }
    }

    /**
     * 静默回滚库存：失败只记日志不抛出。
     * <p>回滚发生在「订单已经取消/失败」之后，此时再抛异常也救不回订单，
     * 反而会让用户看到一个莫名其妙的报错。库存差异由对账任务兜底。</p>
     */
    private void rollbackStockQuietly(Long sessionId, int count, String orderNo, BigDecimal price) {
        try {
            venueClient.rollbackStock(StockChangeDTO.builder()
                    .sessionId(sessionId)
                    .count(count)
                    .orderNo(orderNo)
                    .rollback(Boolean.TRUE)
                    .price(price)
                    .build());
        } catch (Exception e) {
            log.error("回滚库存失败，需人工对账 sessionId={} count={} orderNo={}",
                    sessionId, count, orderNo, e);
        }
    }

    private String fetchRefundRuleText(SessionDTO session) {
        try {
            // 退改文案由场馆服务的规则引擎生成，这里只是透传，避免规则口径不一致
            Result<String> result = venueClient.refundRuleText(session.getActivityId(), session.getVenueId());
            if (result != null && result.isSuccess() && result.getData() != null) {
                return result.getData();
            }
        } catch (Exception e) {
            log.debug("获取退改说明失败 activityId={}", session.getActivityId(), e);
        }
        return "开场前 24 小时可免费退款，24 小时内收取 30% 手续费";
    }

    private String payloadOf(Order order, String... extraKeyValues) {
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"orderNo\":\"").append(order.getOrderNo()).append("\",");
        sb.append("\"userId\":").append(order.getUserId()).append(",");
        sb.append("\"activityId\":").append(order.getActivityId()).append(",");
        sb.append("\"venueId\":").append(order.getVenueId()).append(",");
        sb.append("\"sessionId\":").append(order.getSessionId()).append(",");
        sb.append("\"peopleCount\":").append(order.getPeopleCount()).append(",");
        sb.append("\"payAmount\":\"").append(order.getPayAmount()).append("\"");
        for (int i = 0; i + 1 < extraKeyValues.length; i += 2) {
            sb.append(",\"").append(extraKeyValues[i]).append("\":\"")
                    .append(extraKeyValues[i + 1]).append("\"");
        }
        return sb.append("}").toString();
    }

    /**
     * 实体 → VO，顺带算好「按钮能不能点」与支付倒计时。
     */
    public OrderVO toVO(Order order) {
        if (order == null) {
            return null;
        }
        OrderVO vo = new OrderVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setUserId(order.getUserId());
        vo.setVenueId(order.getVenueId());
        vo.setVenueName(order.getVenueName());
        vo.setVenueAddress(order.getVenueAddress());
        vo.setActivityId(order.getActivityId());
        vo.setActivityTitle(order.getActivityTitle());
        vo.setActivityCover(order.getActivityCover());
        vo.setSessionId(order.getSessionId());
        vo.setSessionDate(order.getSessionDate());
        vo.setStartTime(order.getStartTime());
        vo.setEndTime(order.getEndTime());
        vo.setPeopleCount(order.getPeopleCount());
        vo.setUnitPrice(order.getUnitPrice());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setDiscountAmount(order.getDiscountAmount());
        vo.setPayAmount(order.getPayAmount());
        vo.setCouponId(order.getCouponId());
        vo.setStatus(order.getStatus());
        vo.setStatusText(OrderStatusHelper.text(order.getStatus()));
        vo.setContactName(order.getContactName());
        vo.setContactPhone(order.getContactPhone());
        vo.setRemark(order.getRemark());
        vo.setVerifyCode(order.getVerifyCode());
        vo.setVerifyTime(order.getVerifyTime());
        vo.setPayTime(order.getPayTime());
        vo.setCancelTime(order.getCancelTime());
        vo.setCancelReason(order.getCancelReason());
        vo.setExpireTime(order.getExpireTime());
        vo.setFinishTime(order.getFinishTime());
        vo.setCreateTime(order.getCreateTime());

        LocalDateTime start = order.getSessionDate() == null || order.getStartTime() == null
                ? null : LocalDateTime.of(order.getSessionDate(), order.getStartTime());
        boolean started = start != null && start.isBefore(LocalDateTime.now());

        vo.setCancellable(OrderStatusHelper.cancellable(order.getStatus()));
        vo.setRefundable(OrderStatusHelper.refundable(order.getStatus(), started));
        vo.setReviewable(OrderStatusHelper.reviewable(order.getStatus()));

        if (OrderStatus.of(order.getStatus()) == OrderStatus.UNPAID && order.getExpireTime() != null) {
            long remain = Duration.between(LocalDateTime.now(), order.getExpireTime()).getSeconds();
            vo.setPayRemainSeconds(Math.max(remain, 0));
        } else {
            vo.setPayRemainSeconds(0L);
        }

        // 退款中/已退款订单补退款单信息，前端订单卡片要显示"退款 ¥xx（含手续费 ¥y）"
        if (order.getStatus() != null && (order.getStatus() == 5 || order.getStatus() == 6)) {
            Refund refund = refundMapper.selectOne(new LambdaQueryWrapper<Refund>()
                    .eq(Refund::getOrderId, order.getId())
                    .orderByDesc(Refund::getId)
                    .last("LIMIT 1"));
            if (refund != null) {
                vo.setRefundNo(refund.getRefundNo());
                vo.setRefundAmount(refund.getRefundAmount());
                vo.setRefundFee(refund.getFeeAmount());
                vo.setRefundStatus(refund.getStatus());
                vo.setRefundReason(refund.getReason());
            }
        }
        return vo;
    }
}
