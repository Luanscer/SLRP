package com.slrp.order.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 本地消息表（实现最终一致性）。
 *
 * <p><b>要解决的问题</b>：下单成功要同时做三件事——写订单、扣场次库存、核销优惠券。
 * 扣库存必须在下单时同步完成（否则会超卖），但核销优惠券、加会员成长值这类
 * 「次要动作」如果同步做且失败，整个下单就得回滚，用户体验很差。</p>
 *
 * <p><b>做法</b>：本地事务里只写 t_order + 一条 t_local_message(status=0)，
 * 定时任务扫描待投递消息去调用下游，成功置 1，失败 retry_count+1 并指数退避，
 * 超过 3 次置 2 等人工介入。这就是「本地消息表 + 定时补偿」的最终一致性方案。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_local_message")
public class LocalMessage extends BaseEntity {

    private Long id;

    /** ORDER_PAID / ORDER_CANCELLED / ORDER_VERIFIED / ORDER_REFUNDED */
    private String bizType;

    private String bizId;

    private String payload;

    /** 0 待投递 1 成功 2 失败待人工 */
    private Integer status;

    private Integer retryCount;

    private LocalDateTime nextRetry;

    private String errorMsg;
}
