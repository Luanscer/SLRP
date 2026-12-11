package com.slrp.order.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 核销记录（审计：谁在什么时候核销了哪张订单）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_verify_record")
public class VerifyRecord extends BaseEntity {

    private Long id;

    private Long orderId;

    private String orderNo;

    private String verifyCode;

    private Long sessionId;

    private Long venueId;

    private Long operatorId;

    private Integer peopleCount;

    private LocalDateTime verifyTime;
}
