package com.slrp.venue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 商家（入驻主体）。
 * <p>商家是门店的上级；一个商家可以开多家门店，但入驻需要平台审核。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_merchant")
public class Merchant extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String merchantName;

    /** 营业执照号 */
    private String licenseNo;

    private String contactName;

    private String contactPhone;

    private String email;

    private String logo;

    private String description;

    /** 0 待审核 1 已通过 2 已驳回 */
    private Integer auditStatus;

    private String auditRemark;

    private LocalDateTime auditTime;

    /** 0 禁用 1 正常 */
    private Integer status;
}
