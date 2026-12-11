package com.slrp.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 登录请求：支持「手机号 + 密码」与「手机号 + 验证码」两种方式。
 */
@Data
public class LoginDTO {

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    /** 密码登录时必填 */
    private String password;

    /** 验证码登录时必填 */
    private String code;

    /** 登录方式：pwd / sms，默认 pwd */
    private String loginType = "pwd";
}
