package com.slrp.venue.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 商家入驻申请入参（B 端 C 用户）。
 *
 * <p>只暴露申请时允许提交的字段；id / auditStatus / auditRemark / auditTime / status /
 * applicantUserId / roleBound 等内部字段由服务端决定，不接受客户端传入，
 * 避免「实体直绑」被越权字段污染。</p>
 */
@Data
public class MerchantApplyDTO implements Serializable {

    @NotBlank(message = "商家名称不能为空")
    @Size(max = 100, message = "商家名称最多 100 字")
    private String merchantName;

    @Size(max = 50, message = "营业执照号最多 50 字")
    private String licenseNo;

    @NotBlank(message = "联系人不能为空")
    @Size(max = 50, message = "联系人最多 50 字")
    private String contactName;

    @NotBlank(message = "联系电话不能为空")
    @Size(max = 20, message = "联系电话最多 20 字")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String contactPhone;

    @Size(max = 100, message = "邮箱最多 100 字")
    @Email(message = "邮箱格式不正确")
    private String email;

    @Size(max = 255, message = "Logo 地址最多 255 字")
    private String logo;

    @Size(max = 500, message = "商家简介最多 500 字")
    private String description;
}
