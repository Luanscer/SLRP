package com.slrp.order.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款申请单。
 * <p>{@code ruleSnapshot} 记录申请时命中的退改规则，事后规则被改也不影响本单的仲裁依据。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_refund")
public class Refund extends BaseEntity {

    private Long id;

    private String refundNo;

    private Long orderId;

    private String orderNo;

    private Long userId;

    private Long venueId;

    private BigDecimal refundAmount;

    private BigDecimal feeAmount;

    private String reason;

    private String ruleSnapshot;

    /** 0 待审核 1 已通过 2 已驳回 */
    private Integer status;

    private Long auditUserId;

    private LocalDateTime auditTime;

    private String auditRemark;

    private LocalDateTime refundTime;
}
