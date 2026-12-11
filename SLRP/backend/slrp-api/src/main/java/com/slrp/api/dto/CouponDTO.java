package com.slrp.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券模板 + 用户领取记录合并视图（跨服务）。
 * <p>order-service 下单试算时调用 user-service 校验可用性与抵扣金额。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CouponDTO implements Serializable {

    /** 用户券 ID（t_user_coupon.id），下单时回传 */
    private Long userCouponId;

    /** 券模板 ID */
    private Long couponId;

    private String title;

    /** 1 满减 2 折扣 */
    private Integer type;

    /** 满减门槛金额 */
    private BigDecimal threshold;

    /** 满减面额 / 折扣值（如 0.85 表示 85 折） */
    private BigDecimal value;

    /** 0 未使用 1 已使用 2 已过期 */
    private Integer status;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /** 是否仅限该门店使用（null 表示全平台通用） */
    private Long limitVenueId;
}
