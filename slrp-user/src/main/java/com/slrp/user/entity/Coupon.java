package com.slrp.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券模板实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_coupon")
public class Coupon extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    /** 1 满减 2 折扣 */
    private Integer type;

    /** 使用门槛，0 表示无门槛 */
    private BigDecimal threshold;

    /** 满减面额；折扣时为折扣率如 0.85 */
    private BigDecimal value;

    /** 发行总量，0 表示不限 */
    private Integer totalCount;

    private Integer remainCount;

    /** 每人限领张数 */
    private Integer limitPerUser;

    /** 限定门店，null 表示全平台通用 */
    private Long limitVenueId;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /** 0 停用 1 启用 */
    private Integer status;

    private String remark;

    @Version
    private Integer version;
}
