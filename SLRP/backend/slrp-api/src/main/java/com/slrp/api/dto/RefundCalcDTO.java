package com.slrp.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 退改规则计算结果（跨服务）。
 * <p>规则引擎只存在于 venue-service，order-service 申请退款时调用它拿到
 * 「该扣多少、实退多少」，避免两个服务各留一份 if-else 导致口径不一致。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundCalcDTO implements Serializable {

    /** 手续费 */
    private BigDecimal feeAmount;

    /** 实退金额 */
    private BigDecimal refundAmount;

    /** 命中的扣费比例 */
    private BigDecimal feeRate;

    /** 命中的规则 ID（审计用） */
    private Long ruleId;

    /** 命中的规则名称（写进退款单快照） */
    private String ruleName;

    /** 距开场的实际小时数 */
    private Long hoursBefore;

    /** 规则给出的说明文案，如「24小时内扣30%」 */
    private String ruleSnapshot;
}
