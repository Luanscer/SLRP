package com.slrp.venue.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.ResultCode;
import com.slrp.common.util.GeoUtils;
import com.slrp.venue.dto.ActivityQuery;
import com.slrp.venue.dto.ActivitySaveDTO;
import com.slrp.venue.dto.ActivityVO;
import com.slrp.venue.entity.Activity;
import com.slrp.venue.entity.ActivityImage;
import com.slrp.venue.entity.Category;
import com.slrp.venue.entity.Venue;
import com.slrp.venue.mapper.ActivityImageMapper;
import com.slrp.venue.mapper.ActivityMapper;
import com.slrp.venue.mapper.CategoryMapper;
import com.slrp.venue.mapper.SessionMapper;
import com.slrp.venue.mapper.VenueMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 体验项目服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityService {

    private static final DateTimeFormatter NEXT_SESSION_FMT =
            DateTimeFormatter.ofPattern("MM-dd HH:mm");

    private final ActivityMapper activityMapper;
    private final ActivityImageMapper imageMapper;
    private final VenueMapper venueMapper;
    private final CategoryMapper categoryMapper;
    private final SessionMapper sessionMapper;
    private final SessionService sessionService;
    private final RefundRuleService refundRuleService;

    /* ==================== C 端查询 ==================== */

    /**
     * 项目分页列表。
     */
    public PageResult<ActivityVO> page(ActivityQuery query) {
        LambdaQueryWrapper<Activity> wrapper = new LambdaQueryWrapper<Activity>()
                .eq(query.getCategoryId() != null, Activity::getCategoryId, query.getCategoryId())
                .eq(query.getVenueId() != null, Activity::getVenueId, query.getVenueId())
                .eq(Boolean.TRUE.equals(query.getOnlyOnline()), Activity::getStatus, 1)
                .ge(query.getMinPrice() != null, Activity::getPrice, query.getMinPrice())
                .le(query.getMaxPrice() != null, Activity::getPrice, query.getMaxPrice());

        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(Activity::getTitle, kw).or().like(Activity::getSubtitle, kw));
        }

        // 城市筛选需要关联门店表
        if (query.getCity() != null && !query.getCity().isBlank()) {
            List<Long> venueIds = venueMapper.selectList(new LambdaQueryWrapper<Venue>()
                            .select(Venue::getId)
                            .eq(Venue::getCity, query.getCity()))
                    .stream().map(Venue::getId).toList();
            if (venueIds.isEmpty()) {
                return PageResult.empty(query.resolvePageNum(), query.resolvePageSize());
            }
            wrapper.in(Activity::getVenueId, venueIds);
        }

        // 距离排序：与门店列表同理，内存排序
        boolean distanceSort = "distance".equalsIgnoreCase(query.getSortBy())
                && query.getLatitude() != null && query.getLongitude() != null;

        if (distanceSort) {
            List<Activity> all = activityMapper.selectList(wrapper);
            List<ActivityVO> vos = toVOList(all, query.getLatitude(), query.getLongitude(), false);
            vos = vos.stream().filter(v -> v.getDistanceKm() != null)
                    .sorted(Comparator.comparing(ActivityVO::getDistanceKm))
                    .collect(Collectors.toList());
            int from = (int) Math.min((query.resolvePageNum() - 1) * query.resolvePageSize(), vos.size());
            int to = (int) Math.min(from + query.resolvePageSize(), vos.size());
            return PageResult.of(query.resolvePageNum(), query.resolvePageSize(),
                    vos.size(), new ArrayList<>(vos.subList(from, to)));
        }

        switch (query.getSortBy() == null ? "default" : query.getSortBy()) {
            case "price_asc" -> wrapper.orderByAsc(Activity::getPrice);
            case "price_desc" -> wrapper.orderByDesc(Activity::getPrice);
            case "sales" -> wrapper.orderByDesc(Activity::getSoldCount);
            case "rating" -> wrapper.orderByDesc(Activity::getRating);
            default -> wrapper.orderByDesc(Activity::getSoldCount).orderByDesc(Activity::getRating);
        }

        Page<Activity> page = activityMapper.selectPage(
                new Page<>(query.resolvePageNum(), query.resolvePageSize()), wrapper);
        List<ActivityVO> vos = toVOList(page.getRecords(),
                query.getLatitude(), query.getLongitude(), false);
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(), vos);
    }

    /**
     * 项目详情：补全图集、门店信息、品类名与场次日历。
     */
    public ActivityVO detail(Long activityId, BigDecimal lat, BigDecimal lng) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        List<ActivityVO> vos = toVOList(List.of(activity), lat, lng, true);
        ActivityVO vo = vos.get(0);

        // 场次日历（37 格：前天 ~ 今天+34）
        List<com.slrp.venue.dto.CalendarDayVO> days = sessionService.calendarDays(activityId);
        vo.setCalendar(days);
        List<com.slrp.venue.dto.SessionVO> flat = days.stream()
                .filter(d -> com.slrp.venue.dto.CalendarDayVO.DAY_ONSALE.equals(d.getDayType()))
                .flatMap(d -> d.getSessions().stream())
                .collect(Collectors.toList());
        vo.setSessions(flat);
        // 退改规则文案（项目级 > 门店级 > 平台默认，由规则引擎自行解析）
        vo.setRefundRuleText(refundRuleService.describe(activityId, activity.getVenueId()));
        return vo;
    }

    /**
     * 门店下的在售项目。
     */
    public List<ActivityVO> listByVenue(Long venueId, boolean onlyOnline) {
        List<Activity> list = activityMapper.selectList(new LambdaQueryWrapper<Activity>()
                .eq(Activity::getVenueId, venueId)
                .eq(onlyOnline, Activity::getStatus, 1)
                .orderByDesc(Activity::getSoldCount));
        return toVOList(list, null, null, false);
    }

    /**
     * 商家自己的项目列表（B 端，含待上架/已下架）。
     */
    public List<ActivityVO> listByMerchantVenues(List<Long> venueIds, Integer status) {
        if (venueIds == null || venueIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Activity> list = activityMapper.selectList(new LambdaQueryWrapper<Activity>()
                .in(Activity::getVenueId, venueIds)
                .eq(status != null, Activity::getStatus, status)
                .orderByDesc(Activity::getId));
        return toVOList(list, null, null, false);
    }

    /* ==================== B 端维护 ==================== */

    @Transactional(rollbackFor = Exception.class)
    public Long save(ActivitySaveDTO dto) {
        Venue venue = venueMapper.selectById(dto.getVenueId());
        if (venue == null) {
            throw new BizException(ResultCode.VENUE_NOT_FOUND);
        }
        if (dto.getMaxPeople() != null && dto.getMinPeople() != null
                && dto.getMaxPeople() < dto.getMinPeople()) {
            throw new BizException(ResultCode.PARAM_ERROR, "单场最大人数不能小于最少成行人数");
        }

        Activity activity = new Activity();
        BeanUtils.copyProperties(dto, activity);
        activity.setImages(dto.getImages());

        if (dto.getId() == null) {
            activity.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
            activity.setRating(new BigDecimal("5.00"));
            activity.setReviewCount(0);
            activity.setSoldCount(0);
            activity.setDurationMinutes(dto.getDurationMinutes() == null ? 120 : dto.getDurationMinutes());
            activity.setMinPeople(dto.getMinPeople() == null ? 1 : dto.getMinPeople());
            activity.setMaxPeople(dto.getMaxPeople() == null ? 10 : dto.getMaxPeople());
            activity.setMinGroupSize(dto.getMinGroupSize() == null ? 0 : dto.getMinGroupSize());
            activity.setAdvanceHours(dto.getAdvanceHours() == null ? 0 : dto.getAdvanceHours());
            activityMapper.insert(activity);
            log.info("新增项目 id={} title={}", activity.getId(), activity.getTitle());
            return activity.getId();
        }

        Activity exists = activityMapper.selectById(dto.getId());
        if (exists == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        activity.setRating(null);
        activity.setReviewCount(null);
        activity.setSoldCount(null);
        activityMapper.updateById(activity);
        return activity.getId();
    }

    /**
     * 上架 / 下架。
     * <p>下架前检查是否还有未来场次在售：若仍有，说明用户还能买到，
     * 直接下架会造成「买了却看不到商品」的体验断裂。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long activityId, Integer status) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        if (status != null && status == 2) {
            int future = sessionMapper.countFutureSessions(activityId, LocalDateTime.now());
            if (future > 0) {
                log.warn("项目下架时仍有 {} 个在售场次 activityId={}", future, activityId);
            }
        }
        Activity update = new Activity();
        update.setId(activityId);
        update.setStatus(status);
        activityMapper.updateById(update);
    }

    /**
     * 评价后回调：累加评价数与滚动评分。
     */
    @Transactional(rollbackFor = Exception.class)
    public void addReview(Long activityId, Integer score) {
        if (activityId == null || score == null) {
            return;
        }
        int s = Math.max(1, Math.min(5, score));
        activityMapper.addReview(activityId, s);
    }

    /**
     * 评价评分被修改后校准：rating = (rating * review_count + delta) / review_count，
     * 结果夹在 1~5 之间避免脏数据；评价数不变。评论数 0 时直接忽略。
     */
    @Transactional(rollbackFor = Exception.class)
    public void adjustReviewScore(Long activityId, Integer delta) {
        if (activityId == null || delta == null || delta == 0) {
            return;
        }
        activityMapper.adjustReviewScore(activityId, delta);
    }

    /**
     * 核销后回调：累加销量。
     */
    @Transactional(rollbackFor = Exception.class)
    public void increaseSold(Long activityId, Integer count) {
        if (activityId == null) {
            return;
        }
        activityMapper.increaseSold(activityId, count == null ? 1 : count);
    }

    /* ==================== 图集 ==================== */

    public List<String> listImages(Long activityId) {
        return imageMapper.selectList(new LambdaQueryWrapper<ActivityImage>()
                        .eq(ActivityImage::getActivityId, activityId)
                        .orderByAsc(ActivityImage::getSort))
                .stream().map(ActivityImage::getUrl).collect(Collectors.toList());
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveImages(Long activityId, List<String> urls) {
        imageMapper.delete(new LambdaQueryWrapper<ActivityImage>()
                .eq(ActivityImage::getActivityId, activityId));
        if (urls == null || urls.isEmpty()) {
            return;
        }
        int sort = 0;
        for (String url : urls) {
            if (url == null || url.isBlank()) {
                continue;
            }
            ActivityImage image = new ActivityImage();
            image.setActivityId(activityId);
            image.setUrl(url.trim());
            image.setSort(sort++);
            imageMapper.insert(image);
        }
    }

    /* ==================== 转换 ==================== */

    private List<ActivityVO> toVOList(List<Activity> activities, BigDecimal lat, BigDecimal lng,
                                      boolean detail) {
        if (activities == null || activities.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> venueIds = activities.stream().map(Activity::getVenueId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Venue> venueMap = venueIds.isEmpty() ? Collections.emptyMap()
                : venueMapper.selectBatchIds(venueIds).stream()
                .collect(HashMap::new, (m, v) -> m.put(v.getId(), v), HashMap::putAll);

        Set<Long> categoryIds = activities.stream().map(Activity::getCategoryId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> categoryNames = categoryIds.isEmpty() ? Collections.emptyMap()
                : categoryMapper.selectBatchIds(categoryIds).stream()
                .collect(HashMap::new, (m, c) -> m.put(c.getId(), c.getName()), HashMap::putAll);

        List<ActivityVO> result = new ArrayList<>(activities.size());
        for (Activity a : activities) {
            ActivityVO vo = new ActivityVO();
            BeanUtils.copyProperties(a, vo);
            vo.setHighlights(splitCsv(a.getHighlights()));
            vo.setCategoryName(categoryNames.get(a.getCategoryId()));

            Venue venue = venueMap.get(a.getVenueId());
            if (venue != null) {
                vo.setVenueName(venue.getVenueName());
                vo.setVenueAddress(venue.getAddress());
                if (lat != null && lng != null
                        && venue.getLatitude() != null && venue.getLongitude() != null) {
                    double km = GeoUtils.distanceKm(lat.doubleValue(), lng.doubleValue(),
                            venue.getLatitude().doubleValue(), venue.getLongitude().doubleValue());
                    if (km >= 0) {
                        vo.setDistanceKm(Math.round(km * 100) / 100.0);
                        vo.setDistanceText(GeoUtils.formatDistance(km));
                    }
                }
            }

            if (detail) {
                vo.setImages(listImages(a.getId()));
            } else {
                vo.setNextSessionText(nextSessionText(a.getId()));
            }
            result.add(vo);
        }
        return result;
    }

    /**
     * 列表页展示「最近可约场次」。只查一次最小时间，不做全量拉取。
     */
    private String nextSessionText(Long activityId) {
        List<com.slrp.venue.entity.Session> sessions = sessionMapper.listByActivityAndDateRange(
                activityId, LocalDate.now(), LocalDate.now().plusDays(14));
        return sessions.stream()
                .filter(s -> s.getStatus() != null && s.getStatus() == 1
                        && s.getRemainingSeats() != null && s.getRemainingSeats() > 0)
                .map(com.slrp.venue.entity.Session::startDateTime)
                .filter(Objects::nonNull)
                .min(LocalDateTime::compareTo)
                .map(t -> "最近可约 " + t.format(NEXT_SESSION_FMT))
                .orElse("近期暂无可约场次");
    }

    private List<String> splitCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(csv.split(",")).map(String::trim)
                .filter(s -> !s.isEmpty()).collect(Collectors.toList());
    }

    /**
     * 开售提醒所需的最小项目摘要（标题、封面、项目状态、门店名与门店状态）。
     * 用户服务只有用户库，定时发送提醒时需要这份信息判断项目是否仍可售。
     */
    public com.slrp.api.dto.ReminderActivityDTO reminderInfo(Long activityId) {
        Activity act = activityMapper.selectById(activityId);
        if (act == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        com.slrp.api.dto.ReminderActivityDTO dto = new com.slrp.api.dto.ReminderActivityDTO();
        dto.setActivityId(act.getId());
        dto.setTitle(act.getTitle());
        dto.setCoverImage(act.getCoverImage());
        dto.setStatus(act.getStatus());
        Venue venue = venueMapper.selectById(act.getVenueId());
        if (venue != null) {
            dto.setVenueName(venue.getVenueName());
            dto.setVenueStatus(venue.getStatus());
        }
        return dto;
    }
}
