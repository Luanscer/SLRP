package com.slrp.user.controller;

import com.slrp.common.context.UserContext;
import com.slrp.common.result.Result;
import com.slrp.user.dto.UpdateProfileDTO;
import com.slrp.user.entity.Member;
import com.slrp.user.entity.User;
import com.slrp.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 用户资料接口（均需登录态，userId 来自网关透传头）。
 */
@Tag(name = "用户", description = "个人资料 / 会员信息")
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "当前登录用户信息")
    @GetMapping("/profile")
    public Result<Map<String, Object>> profile() {
        Long userId = UserContext.requireUserId();
        User user = userService.getById(userId);
        Member member = userService.getMember(userId);
        Map<String, Object> data = new HashMap<>();
        data.put("user", user);
        data.put("member", member);
        return Result.success(data);
    }

    @Operation(summary = "修改个人资料")
    @PutMapping("/profile")
    public Result<User> updateProfile(@Valid @RequestBody UpdateProfileDTO dto) {
        return Result.success(userService.updateProfile(UserContext.requireUserId(), dto));
    }

    @Operation(summary = "修改密码")
    @PostMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordDTO dto) {
        userService.changePassword(UserContext.requireUserId(), dto.getOldPassword(), dto.getNewPassword());
        return Result.success();
    }

    @Operation(summary = "注销账号", description = "校验密码后注销账号：旧令牌立即失效，个人数据对用户不再可见")
    @PostMapping("/cancel")
    public Result<Void> cancelAccount(@Valid @RequestBody CancelAccountDTO dto) {
        userService.cancelAccount(UserContext.requireUserId(), dto.getPassword());
        return Result.success();
    }

    @Operation(summary = "会员信息")
    @GetMapping("/member")
    public Result<Member> member() {
        return Result.success(userService.getMember(UserContext.requireUserId()));
    }

    @Data
    public static class CancelAccountDTO {

        @NotBlank(message = "请输入登录密码")
        private String password;
    }

    @Data
    public static class ChangePasswordDTO {

        @NotBlank(message = "原密码不能为空")
        private String oldPassword;

        @NotBlank(message = "新密码不能为空")
        @Pattern(regexp = "^[\\x21-\\x7e]{6,20}$", message = "密码需为 6-20 位字母、数字或符号")
        private String newPassword;
    }
}
