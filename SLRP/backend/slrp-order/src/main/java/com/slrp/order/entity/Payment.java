package com.slrp.order.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付记录（模拟支付网关的流水）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_payment")
public class Payment extends BaseEntity {

    private Long id;

    private String paymentNo;

    private Long orderId;

    private String orderNo;

    private Long userId;

    private BigDecimal amount;

    /** 1 模拟支付 2 余额（预留） */
    private Integer channel;

    /** 0 待支付 1 成功 2 失败 3 已退款 */
    private Integer status;

    private LocalDateTime payTime;

    private LocalDateTime refundTime;

    private String tradeNo;
}
