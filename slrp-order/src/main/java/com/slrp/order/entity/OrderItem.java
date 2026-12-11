package com.slrp.order.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 订单明细。当前一种票型写一条聚合记录，为多票型（成人/儿童）扩展预留。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_order_item")
public class OrderItem extends BaseEntity {

    private Long id;

    private Long orderId;

    private String orderNo;

    private Long activityId;

    private Long sessionId;

    private String itemName;

    private Integer peopleCount;

    private BigDecimal unitPrice;

    private BigDecimal amount;
}
