package com.slrp.venue.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.ResultCode;
import com.slrp.common.util.GeoUtils;
import com.slrp.venue.dto.VenueQuery;
import com.slrp.venue.dto.VenueSaveDTO;
import com.slrp.venue.dto.VenueVO;
import com.slrp.venue.entity.Merchant;
import com.slrp.venue.entity.Venue;
import com.slrp.venue.mapper.ActivityMapper;
import com.slrp.venue.mapper.MerchantMapper;
import com.slrp.venue.mapper.VenueMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 门店服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VenueService {

    private final VenueMapper venueMapper;
    private final MerchantMapper merchantMapper;
    private final ActivityMapper activityMapper;

    /* ==================== C 端查询 ==================== */

    /**
     * 门店分页列表。
     * <p>距离排序时不能交给数据库（Haversine 在 SQL 里算会失去索引），
     * 因此先按城市/关键词把候选集缩小，再在内存里算距离并排序分页。</p>
     */
    public PageResult<VenueVO> page(VenueQuery query) {
        LambdaQueryWrapper<Venue> wrapper = new LambdaQueryWrapper<Venue>()
                .eq(query.getCity() != null && !query.getCity().isBlank(), Venue::getCity, query.getCity())
                .eq(query.getDistrict() != null && !query.getDistrict().isBlank(),
                        Venue::getDistrict, query.getDistrict())
                .eq(Boolean.TRUE.equals(query.getOnlyOpen()), Venue::getStatus, 1);

        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(Venue::getVenueName, kw).or().like(Venue::getAddress, kw));
        }

        // 按品类筛选：先找出该品类下的门店 ID
        if (query.getCategoryId() != null) {
            List<Long> venueIds = activityMapper.selectList(
                            new LambdaQueryWrapper<com.slrp.venue.entity.Activity>()
                                    .select(com.slrp.venue.entity.Activity::getVenueId)
                                    .eq(com.slrp.venue.entity.Activity::getCategoryId, query.getCategoryId())
                                    .eq(com.slrp.venue.entity.Activity::getStatus, 1))
                    .stream().map(com.slrp.venue.entity.Activity::getVenueId).distinct().toList();
            if (venueIds.isEmpty()) {
                return PageResult.empty(query.resolvePageNum(), query.resolvePageSize());
            }
            wrapper.in(Venue::getId, venueIds);
        }

        boolean distanceSort = "distance".equalsIgnoreCase(query.getSortBy())
                && query.getLatitude() != null && query.getLongitude() != null;

        if (distanceSort) {
            // 距离优先：取全量候选，内存计算后分页
            List<Venue> all = venueMapper.selectList(wrapper);
            List<VenueVO> vos = toVOList(all, query.getLatitude(), query.getLongitude());
            if (query.getMaxDistanceKm() != null && query.getMaxDistanceKm() > 0) {
                vos = vos.stream()
                        .filter(v -> v.getDistanceKm() != null && v.getDistanceKm() <= query.getMaxDistanceKm())
                        .toList();
            }
            vos = new ArrayList<>(vos);
            vos.sort(Comparator.comparing(VenueVO::getDistanceKm,
                    Comparator.nullsLast(Comparator.naturalOrder())));
            return slice(vos, query.resolvePageNum(), query.resolvePageSize());
        }

        // 其余排序交给数据库
        switch (query.getSortBy() == null ? "default" : query.getSortBy()) {
            case "rating" -> wrapper.orderByDesc(Venue::getRating);
            case "sales" -> wrapper.orderByDesc(Venue::getOrderCount);
            default -> wrapper.orderByDesc(Venue::getRating).orderByDesc(Venue::getOrderCount);
        }

        Page<Venue> page = venueMapper.selectPage(
                new Page<>(query.resolvePageNum(), query.resolvePageSize()), wrapper);
        List<VenueVO> vos = toVOList(page.getRecords(), query.getLatitude(), query.getLongitude());
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(), vos);
    }

    /**
     * 门店详情。
     */
    public VenueVO detail(Long venueId, java.math.BigDecimal lat, java.math.BigDecimal lng) {
        Venue venue = venueMapper.selectById(venueId);
        if (venue == null) {
            throw new BizException(ResultCode.VENUE_NOT_FOUND);
        }
        return toVOList(List.of(venue), lat, lng).get(0);
    }

    /**
     * 商家自己的门店列表（B 端）。
     */
    public List<VenueVO> listByMerchant(Long merchantId, Integer status) {
       LambdaQueryWrapper<Venue> wrapper = new LambdaQueryWrapper<Venue>()
                .eq(Venue::getMerchantId, merchantId)
                .eq(status != null, Venue::getStatus, status)
                .orderByDesc(Venue::getId);
        return toVOList(venueMapper.selectList(wrapper), null, null);
    }

    /* ==================== B 端维护 ==================== */

    /**
     * 商家名下门店 ID 列表（供 order-service 按商家筛订单）。
     * <p>只返回 ID：交易服务不需要门店详情，传整个对象既浪费带宽又扩大耦合面。</p>
     */
    public List<Long> listVenueIdsByMerchant(Long merchantId) {
        if (merchantId == null) {
            return List.of();
        }
        return venueMapper.selectList(new LambdaQueryWrapper<Venue>()
                        .select(Venue::getId)
                        .eq(Venue::getMerchantId, merchantId))
                .stream().map(Venue::getId).toList();
    }

    /**
     * 按 ID 批量查询门店名称（id -> venueName），供用户服务展示优惠券限定门店。
     * <p>查不到的门店不出现在结果里，调用方按 null 处理即可。</p>
     */
    public Map<Long, String> namesByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        return venueMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Venue::getId, Venue::getVenueName));
    }

    @Transactional(rollbackFor = Exception.class)
    public Long save(VenueSaveDTO dto) {
        Merchant merchant = merchantMapper.selectById(dto.getMerchantId());
        if (merchant == null) {
            throw new BizException(ResultCode.MERCHANT_NOT_FOUND);
        }
        if (merchant.getAuditStatus() == null || merchant.getAuditStatus() != 1) {
            throw new BizException(ResultCode.MERCHANT_NOT_APPROVED, "商家尚未通过入驻审核，不能创建门店");
        }

        Venue venue = new Venue();
        BeanUtils.copyProperties(dto, venue);

        if (dto.getId() == null) {
            venue.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
            venue.setRating(new java.math.BigDecimal("5.00"));
            venue.setReviewCount(0);
            venue.setOrderCount(0);
            venueMapper.insert(venue);
            log.info("新增门店 id={} name={}", venue.getId(), venue.getVenueName());
            return venue.getId();
        }

        Venue exists = venueMapper.selectById(dto.getId());
        if (exists == null) {
            throw new BizException(ResultCode.VENUE_NOT_FOUND);
        }
        // 评分、统计字段不允许通过该接口覆盖
        venue.setRating(null);
        venue.setReviewCount(null);
        venue.setOrderCount(null);
        venueMapper.updateById(venue);
        return venue.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long venueId, Integer status) {
        Venue venue = venueMapper.selectById(venueId);
        if (venue == null) {
            throw new BizException(ResultCode.VENUE_NOT_FOUND);
        }
        Venue update = new Venue();
        update.setId(venueId);
        update.setStatus(status);
        venueMapper.updateById(update);
    }

    /**
     * 累加门店成交单数（订单核销/支付成功后由 order-service 间接触发）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void increaseOrderCount(Long venueId) {
        Venue venue = venueMapper.selectById(venueId);
        if (venue == null) {
            return;
        }
        Venue update = new Venue();
        update.setId(venueId);
        update.setOrderCount((venue.getOrderCount() == null ? 0 : venue.getOrderCount()) + 1);
        venueMapper.updateById(update);
    }

    /* ==================== 转换 ==================== */

    private List<VenueVO> toVOList(List<Venue> venues, java.math.BigDecimal lat, java.math.BigDecimal lng) {
        if (venues == null || venues.isEmpty()) {
            return Collections.emptyList();
        }
        // 批量取商家名，避免 N+1
        Set<Long> merchantIds = venues.stream().map(Venue::getMerchantId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> merchantNames = merchantIds.isEmpty()
                ? Collections.emptyMap()
                : merchantMapper.selectBatchIds(merchantIds).stream()
                .collect(HashMap::new, (m, x) -> m.put(x.getId(), x.getMerchantName()), HashMap::putAll);

        // 一次 GROUP BY 统计各门店在售项目数，避免卡片上「N 个项目」逐个 count 造成 N+1
        Map<Long, Integer> activityCounts = countActivities(venues);

        return venues.stream().map(v -> {
            VenueVO vo = new VenueVO();
            BeanUtils.copyProperties(v, vo);
            vo.setMerchantName(merchantNames.get(v.getMerchantId()));
            vo.setActivityCount(activityCounts.getOrDefault(v.getId(), 0));
            vo.setImages(splitCsv(v.getImages()));
            vo.setFacilities(splitCsv(v.getFacilities()));
            if (lat != null && lng != null && v.getLatitude() != null && v.getLongitude() != null) {
                double km = GeoUtils.distanceKm(lat.doubleValue(), lng.doubleValue(),
                        v.getLatitude().doubleValue(), v.getLongitude().doubleValue());
                vo.setDistanceKm(km < 0 ? null : Math.round(km * 100) / 100.0);
                vo.setDistanceText(GeoUtils.formatDistance(km));
            }
            return vo;
        }).collect(Collectors.toList());
    }

    /**
     * 批量统计门店的在售项目数。
     * <p>返回 Map 而非直接改 VO，是为了让调用方在流式装配时直接 getOrDefault，
     * 缺失（该门店没有在售项目）时自然落到 0。</p>
     */
    private Map<Long, Integer> countActivities(List<Venue> venues) {
        List<Long> venueIds = venues.stream().map(Venue::getId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toList());
        if (venueIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, Integer> result = new HashMap<>();
        for (Map<String, Object> row : activityMapper.countOnSaleByVenueIds(venueIds)) {
            // 列名用 venue_id（不走驼峰转换，Map 返回值不做下划线→驼峰映射）
            Object vid = row.get("venue_id");
            Object cnt = row.get("cnt");
            if (vid instanceof Number vn && cnt instanceof Number cn) {
                result.put(vn.longValue(), cn.intValue());
            }
        }
        return result;
    }

    private List<String> splitCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(csv.split(",")).map(String::trim)
                .filter(s -> !s.isEmpty()).collect(Collectors.toList());
    }

    private PageResult<VenueVO> slice(List<VenueVO> all, long pageNum, long pageSize) {
        int from = (int) Math.min((pageNum - 1) * pageSize, all.size());
        int to = (int) Math.min(from + pageSize, all.size());
        return PageResult.of(pageNum, pageSize, all.size(), all.subList(from, to));
    }
}
