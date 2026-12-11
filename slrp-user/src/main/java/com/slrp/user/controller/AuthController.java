package com.slrp.user.controller;

import com.slrp.common.result.Result;
import com.slrp.user.dto.LoginDTO;
import com.slrp.user.dto.LoginVO;
import com.slrp.user.dto.RegisterDTO;
import com.slrp.user.service.SmsService;
import com.slrp.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口：注册、登录、验证码。
 * <p>这三个接口在网关侧配置为白名单，不校验令牌。</p>
 */
@Tag(name = "认证", description = "注册 / 登录 / 验证码")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final SmsService smsService;

    @Operation(summary = "发送验证码", description = "scene 取值：register / login / reset；演示环境验证码固定 123456")
    @PostMapping("/code")
    public Result<Void> sendCode(@Valid @RequestBody SendCodeDTO dto) {
        smsService.sendCode(dto.getPhone(), dto.getScene());
        return Result.success();
    }

    @Operation(summary = "注册", description = "手机号 + 验证码 + 密码")
    @PostMapping("/register")
    public Result<LoginVO> register(@Valid @RequestBody RegisterDTO dto) {
        return Result.success(userService.register(dto));
    }

    @Operation(summary = "登录", description = "loginType=pwd 密码登录；loginType=sms 验证码登录")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.success(userService.login(dto));
    }

    @Data
    public static class SendCodeDTO {

        @NotBlank(message = "手机号不能为空")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        private String phone;

        /** register / login / reset */
        private String scene = "register";
    }
}
