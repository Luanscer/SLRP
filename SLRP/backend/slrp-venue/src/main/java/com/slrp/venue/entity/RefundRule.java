package com.slrp.venue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 阶梯退改规则。
 * <p>退改手续费不硬编码在代码里，而是配置成「时间区间 → 扣费比例」。
 * 语义：距开场还有 min_hours_before 小时以上、且不足 max_hours_before 小时时，
 * 退款扣费比例为 fee_rate。</p>
 *
 * <p>例：</p>
 * <ul>
 *   <li>{@code min=24, max=99999, fee=0.00}　提前 24 小时以上免费退</li>
 *   <li>{@code min=2,  max=24,    fee=0.30}　提前 2~24 小时退，扣 30%</li>
 *   <li>{@code min=0,  max=2,     fee=1.00}　开场前 2 小时内不可退</li>
 * </ul>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_refund_rule")
public class RefundRule extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String ruleName;

    /** 适用门店，null 为平台默认 */
    private Long venueId;

    /** 适用项目，null 为该门店通用 */
    private Long activityId;

    /** 区间下界（小时，含） */
    private Integer minHoursBefore;

    /** 区间上界（小时，不含） */
    private Integer maxHoursBefore;

    /** 扣费比例 0.00~1.00 */
    private BigDecimal feeRate;

    /** 0 停用 1 启用 */
    private Integer status;
}
