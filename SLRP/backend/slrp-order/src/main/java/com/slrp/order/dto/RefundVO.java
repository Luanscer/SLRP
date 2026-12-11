package com.slrp.order.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款单视图对象。
 */
@Data
public class RefundVO implements Serializable {

    private Long id;

    private String refundNo;

    private Long orderId;

    private String orderNo;

    private Long userId;

    private String userNickname;

    private Long venueId;

    private String venueName;

    private String activityTitle;

    private BigDecimal payAmount;

    private BigDecimal refundAmount;

    private BigDecimal feeAmount;

    private String reason;

    private String ruleSnapshot;

    /** 0 待审核 1 已通过 2 已驳回 */
    private Integer status;

    private String statusText;

    private Long auditUserId;

    private LocalDateTime auditTime;

    private String auditRemark;

    private LocalDateTime refundTime;

    private LocalDateTime createTime;
}
