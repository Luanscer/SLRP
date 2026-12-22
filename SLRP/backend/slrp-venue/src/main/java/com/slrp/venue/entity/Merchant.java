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

    /**
     * 提交入驻申请的用户 ID。
     * <p>审核通过后要把它写回 t_user.role / merchant_id，所以必须在下单申请时就固化身份。
     * 不能用 contact_phone 反查用户：用户可能改绑手机号，商家联系人也未必是登录账号本人。</p>
     */
    private Long applicantUserId;

    private String auditRemark;

    private LocalDateTime auditTime;

    /** 审核通过后申请人角色是否已绑定成功（0 否 1 是，失败可由定时任务补偿重试） */
    private Integer roleBound;

    /** 角色绑定成功时间 */
    private LocalDateTime roleBindTime;

    /** 0 禁用 1 正常 */
    private Integer status;
}
