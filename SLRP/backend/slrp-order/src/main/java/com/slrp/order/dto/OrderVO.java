package com.slrp.order.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 订单视图对象（列表与详情共用）。
 */
@Data
public class OrderVO implements Serializable {

    private Long id;

    private String orderNo;

    private Long userId;

    private Long venueId;

    private String venueName;

    private String venueAddress;

    private Long activityId;

    private String activityTitle;

    private String activityCover;

    private Long sessionId;

    private LocalDate sessionDate;

    private LocalTime startTime;

    private LocalTime endTime;

    private Integer peopleCount;

    private BigDecimal unitPrice;

    private BigDecimal totalAmount;

    private BigDecimal discountAmount;

    private BigDecimal payAmount;

    private Long couponId;

    private Integer status;

    /** 状态中文，如「待使用」 */
    private String statusText;

    /** 是否可取消、可退款、可核销、可评价，前端据此决定按钮 */
    private Boolean cancellable;

    private Boolean refundable;

    private Boolean reviewable;

    private String contactName;

    private String contactPhone;

    private String remark;

    private String verifyCode;

    private LocalDateTime verifyTime;

    private LocalDateTime payTime;

    private LocalDateTime cancelTime;

    private String cancelReason;

    private LocalDateTime expireTime;

    private LocalDateTime finishTime;

    private LocalDateTime createTime;

    /** 距离支付截止还剩多少秒（待支付状态才有意义），前端倒计时用 */
    private Long payRemainSeconds;

    /** 退款单信息（仅退款中/已退款状态填充） */
    private String refundNo;

    private BigDecimal refundAmount;

    private BigDecimal refundFee;

    private Integer refundStatus;

    private String refundReason;

    /** 评价信息（已评价状态填充） */
    private Integer rating;

    private String reviewContent;
}
