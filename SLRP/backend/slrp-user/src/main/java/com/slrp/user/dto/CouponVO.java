package com.slrp.user.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 券包条目视图：用户券 + 券模板的合并展示对象。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CouponVO {

    /** 用户券 ID（t_user_coupon.id），下单时使用 */
    private Long userCouponId;

    private Long couponId;

    private String title;

    /** 1 满减 2 折扣 */
    private Integer type;

    private BigDecimal threshold;

    private BigDecimal value;

    /** 0 未使用 1 已使用 2 已过期 */
    private Integer status;

    private String orderNo;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Long limitVenueId;

    private String remark;

    /** 展示用文案，例如「满 200 减 30」「8.5 折」 */
    private String displayRule;
}
