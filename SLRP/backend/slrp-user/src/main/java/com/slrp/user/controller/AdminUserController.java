package com.slrp.user.controller;

import com.slrp.common.annotation.RequireRole;
import com.slrp.common.constant.CommonConstants;
import com.slrp.common.result.PageQuery;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.user.entity.User;
import com.slrp.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端用户接口：需要 ADMIN 角色。
 */
@Tag(name = "管理端-用户", description = "平台用户管理")
@RestController
@RequestMapping("/admin/user")
@RequireRole(CommonConstants.ROLE_ADMIN)
@RequiredArgsConstructor
public class AdminUserController {

    private final UserService userService;

    @Operation(summary = "用户分页列表")
    @GetMapping("/page")
    public Result<PageResult<User>> page(@RequestParam(defaultValue = "1") long pageNum,
                                         @RequestParam(defaultValue = "10") long pageSize,
                                         @RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) Integer status) {
        var page = userService.page(PageQuery.safePageNum(pageNum), PageQuery.safePageSize(pageSize), keyword, status);
        return Result.success(PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(), page.getRecords()));
    }

    @Operation(summary = "启用 / 禁用用户", description = "status：0 禁用 1 启用")
    @PutMapping("/{userId}/status")
    public Result<Void> toggleStatus(@PathVariable Long userId, @RequestParam Integer status) {
        userService.toggleStatus(userId, status);
        return Result.success();
    }
}
