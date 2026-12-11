package com.slrp.order.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 下单前预览（不落库），用于确认页展示金额构成。
 * <p>C 端点击「立即预约」后先调此接口，用户看清「原价 × 人数 - 优惠 = 实付」再提交。</p>
 */
@Data
public class OrderPreviewVO implements Serializable {

    private Long sessionId;

    private Long activityId;

    private String activityTitle;

    private String activityCover;

    private String venueName;

    private String venueAddress;

    private LocalDate sessionDate;

    private LocalTime startTime;

    private LocalTime endTime;

    private Integer peopleCount;

    private Integer remainingSeats;

    private BigDecimal unitPrice;

    private BigDecimal totalAmount;

    /** 会员折扣（如 0.98 表示 98 折） */
    private BigDecimal memberDiscount;

    private BigDecimal memberDiscountAmount;

    /** 优惠券抵扣额 */
    private BigDecimal couponDiscountAmount;

    private Long userCouponId;

    private String couponTitle;

    /** 合计优惠 = 会员折扣 + 优惠券 */
    private BigDecimal discountAmount;

    private BigDecimal payAmount;

    /** 该项目的退改说明文案 */
    private String refundRuleText;

    /** 不可下单的原因（null 表示可下单） */
    private String blockReason;

    private Boolean bookable;
}
