package com.slrp.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.slrp.api.dto.CouponDTO;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.ResultCode;
import com.slrp.user.dto.CouponVO;
import com.slrp.user.entity.Coupon;
import com.slrp.user.entity.UserCoupon;
import com.slrp.user.mapper.CouponMapper;
import com.slrp.user.mapper.UserCouponMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 优惠券业务：领券、可用券查询、核销与退回。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponService {

    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;

    private static final int STATUS_UNUSED = 0;
    private static final int STATUS_USED = 1;
    private static final int STATUS_EXPIRED = 2;

    /* ==================== 券模板 ==================== */

    /**
     * 可领取的券列表（在有效期内、启用、且有剩余）。
     */
    public List<Coupon> listAvailable(Long venueId) {
        LocalDateTime now = LocalDateTime.now();
        return couponMapper.selectList(new LambdaQueryWrapper<Coupon>()
                .eq(Coupon::getStatus, 1)
                .le(Coupon::getStartTime, now)
                .ge(Coupon::getEndTime, now)
                .and(venueId != null, w -> w.isNull(Coupon::getLimitVenueId).or().eq(Coupon::getLimitVenueId, venueId))
                .orderByDesc(Coupon::getValue));
    }

    /**
     * 领取优惠券。
     * <p>先原子扣减模板库存（条件更新保证不超发），再插入用户券；
     * 两步在同一事务内，任一步失败都回滚。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public Long receive(Long userId, Long couponId) {
        // SELECT ... FOR UPDATE 锁住券模板行：同一张券的领取被串行化，
        // 下面的「每人限领」计数与扣库存才是并发安全的（否则两个并发请求可能都读到 0 张再各插一张）。
        Coupon coupon = couponMapper.selectByIdForUpdate(couponId);
        if (coupon == null || coupon.getStatus() == null || coupon.getStatus() != 1) {
            throw new BizException(ResultCode.COUPON_NOT_AVAILABLE);
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(coupon.getStartTime()) || now.isAfter(coupon.getEndTime())) {
            throw new BizException(ResultCode.COUPON_NOT_AVAILABLE, "该券不在领取时间内");
        }

        // 每人限领校验
        int limit = coupon.getLimitPerUser() == null ? 1 : coupon.getLimitPerUser();
        Long owned = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getCouponId, couponId));
        if (owned != null && owned >= limit) {
            throw new BizException(ResultCode.COUPON_ALREADY_RECEIVED, "已达每人限领 " + limit + " 张");
        }

        // 库存 0 表示不限量
        if (coupon.getTotalCount() != null && coupon.getTotalCount() > 0) {
            int affected = couponMapper.deductStock(couponId);
            if (affected == 0) {
                throw new BizException(ResultCode.COUPON_SOLD_OUT);
            }
        }

        UserCoupon uc = new UserCoupon();
        uc.setUserId(userId);
        uc.setCouponId(couponId);
        uc.setStatus(STATUS_UNUSED);
        uc.setStartTime(coupon.getStartTime());
        uc.setEndTime(coupon.getEndTime());
        userCouponMapper.insert(uc);
        return uc.getId();
    }

    /**
     * 我的券包，status 为空表示全部。
     */
    public List<UserCoupon> myCoupons(Long userId, Integer status) {
        return userCouponMapper.selectList(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getUserId, userId)
                .eq(status != null, UserCoupon::getStatus, status)
                .orderByDesc(UserCoupon::getId));
    }

    /**
     * 我的券包（补齐券模板信息，供列表页直接渲染）。
     */
    public List<CouponVO> myCouponViews(Long userId, Integer status) {
        List<UserCoupon> list = myCoupons(userId, status);
        if (list.isEmpty()) {
            return List.of();
        }
        Set<Long> couponIds = list.stream().map(UserCoupon::getCouponId).collect(Collectors.toSet());
        Map<Long, Coupon> templates = couponMapper.selectBatchIds(couponIds).stream()
                .collect(Collectors.toMap(Coupon::getId, c -> c));

        List<CouponVO> result = new ArrayList<>(list.size());
        for (UserCoupon uc : list) {
            Coupon coupon = templates.get(uc.getCouponId());
            if (coupon == null) {
                continue;
            }
            result.add(CouponVO.builder()
                    .userCouponId(uc.getId())
                    .couponId(coupon.getId())
                    .title(coupon.getTitle())
                    .type(coupon.getType())
                    .threshold(coupon.getThreshold())
                    .value(coupon.getValue())
                    .status(uc.getStatus())
                    .orderNo(uc.getOrderNo())
                    .startTime(uc.getStartTime())
                    .endTime(uc.getEndTime())
                    .limitVenueId(coupon.getLimitVenueId())
                    .remark(coupon.getRemark())
                    .displayRule(displayRule(coupon))
                    .build());
        }
        return result;
    }

    private String displayRule(Coupon coupon) {
        BigDecimal threshold = coupon.getThreshold();
        boolean noThreshold = threshold == null || threshold.compareTo(BigDecimal.ZERO) <= 0;
        String prefix = noThreshold ? "无门槛" : "满 " + threshold.stripTrailingZeros().toPlainString() + " 元";
        if (coupon.getType() != null && coupon.getType() == 2) {
            BigDecimal zhe = coupon.getValue().multiply(BigDecimal.TEN);
            return prefix + " 享 " + zhe.stripTrailingZeros().toPlainString() + " 折";
        }
        return prefix + " 减 " + coupon.getValue().stripTrailingZeros().toPlainString() + " 元";
    }

    /* ==================== 下单试算 ==================== */

    /**
     * 下单前校验用户券可用性，并计算可抵扣金额。
     *
     * @param amount 订单原始金额
     * @return 券信息（value 字段保持原语义，抵扣金额由调用方按 type 计算）
     */
    public CouponDTO checkCoupon(Long userCouponId, Long userId, Long venueId, BigDecimal amount) {
        UserCoupon uc = userCouponMapper.selectById(userCouponId);
        if (uc == null || !uc.getUserId().equals(userId)) {
            throw new BizException(ResultCode.COUPON_NOT_AVAILABLE, "优惠券不存在");
        }
        if (uc.getStatus() != STATUS_UNUSED) {
            throw new BizException(ResultCode.COUPON_NOT_AVAILABLE, "优惠券已使用或已过期");
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(uc.getStartTime()) || now.isAfter(uc.getEndTime())) {
            throw new BizException(ResultCode.COUPON_NOT_AVAILABLE, "优惠券不在有效期内");
        }

        Coupon coupon = couponMapper.selectById(uc.getCouponId());
        if (coupon == null) {
            throw new BizException(ResultCode.COUPON_NOT_AVAILABLE);
        }
        if (coupon.getLimitVenueId() != null && venueId != null && !coupon.getLimitVenueId().equals(venueId)) {
            throw new BizException(ResultCode.COUPON_NOT_AVAILABLE, "该券仅限指定门店使用");
        }
        if (coupon.getThreshold() != null && amount.compareTo(coupon.getThreshold()) < 0) {
            throw new BizException(ResultCode.COUPON_THRESHOLD_NOT_MET,
                    "订单需满 " + coupon.getThreshold().stripTrailingZeros().toPlainString() + " 元可用");
        }
        return CouponDTO.builder()
                .userCouponId(uc.getId())
                .couponId(coupon.getId())
                .title(coupon.getTitle())
                .type(coupon.getType())
                .threshold(coupon.getThreshold())
                .value(coupon.getValue())
                .status(uc.getStatus())
                .startTime(uc.getStartTime())
                .endTime(uc.getEndTime())
                .limitVenueId(coupon.getLimitVenueId())
                .build();
    }

    /**
     * 计算抵扣金额：满减直接减面额（不超过订单金额），折扣按折扣率折算。
     */
    public BigDecimal calculateDiscount(CouponDTO coupon, BigDecimal amount) {
        if (coupon == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal discount;
        if (coupon.getType() != null && coupon.getType() == 2) {
            // 折扣券：value=0.85 表示付 85%，抵扣 15%
            BigDecimal rate = coupon.getValue();
            discount = amount.multiply(BigDecimal.ONE.subtract(rate));
        } else {
            discount = coupon.getValue() == null ? BigDecimal.ZERO : coupon.getValue();
        }
        if (discount.compareTo(amount) > 0) {
            discount = amount;
        }
        return discount.setScale(2, RoundingMode.HALF_UP);
    }

    /* ==================== 跨服务接口 ==================== */

    /**
     * 核销用户券（条件更新保证幂等与并发安全）。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean useCoupon(Long userCouponId, Long userId, String orderNo) {
        int affected = userCouponMapper.useCoupon(userCouponId, userId, orderNo, LocalDateTime.now());
        if (affected == 0) {
            log.warn("优惠券核销失败 userCouponId={} userId={} orderNo={}", userCouponId, userId, orderNo);
            return false;
        }
        return true;
    }

    /**
     * 退回用户券（按订单号定位；userCouponId 仅用于日志定位）。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean restoreCoupon(Long userCouponId, String orderNo) {
        int affected = userCouponMapper.restoreCoupon(orderNo, LocalDateTime.now());
        if (affected > 0) {
            log.info("优惠券已退回 userCouponId={} orderNo={}", userCouponId, orderNo);
        }
        return affected > 0;
    }

    /**
     * 批量过期处理，供定时任务调用。
     */
    public int expireCoupons() {
        return userCouponMapper.expireCoupons(LocalDateTime.now());
    }
}
