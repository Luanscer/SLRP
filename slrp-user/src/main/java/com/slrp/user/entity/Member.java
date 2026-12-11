package com.slrp.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 会员信息表实体（与 t_user 一对一）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_member")
public class Member extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** 0 普通 1 银卡 2 金卡 3 黑卡 */
    private Integer level;

    private Integer growth;

    private BigDecimal totalConsume;

    private Integer orderCount;

    /** 会员折扣率，1.00 表示无折扣 */
    private BigDecimal discount;
}
