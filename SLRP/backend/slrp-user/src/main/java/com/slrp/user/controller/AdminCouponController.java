package com.slrp.user.controller;

import com.slrp.common.annotation.RequireRole;
import com.slrp.common.constant.CommonConstants;
import com.slrp.common.result.PageQuery;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.user.dto.AdminCouponVO;
import com.slrp.user.dto.CouponSaveDTO;
import com.slrp.user.service.AdminCouponService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端优惠券模板接口：需要 ADMIN 角色。
 */
@Tag(name = "管理端-优惠券", description = "优惠券模板维护与领取 / 核销统计")
@RestController
@RequestMapping("/admin/coupon")
@RequireRole(CommonConstants.ROLE_ADMIN)
@RequiredArgsConstructor
public class AdminCouponController {

    private final AdminCouponService adminCouponService;

    @Operation(summary = "优惠券模板分页", description = "status 可选：0 停用 1 启用")
    @GetMapping("/page")
    public Result<PageResult<AdminCouponVO>> page(@RequestParam(defaultValue = "1") long pageNum,
                                                  @RequestParam(defaultValue = "10") long pageSize,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) Integer status) {
        return Result.success(adminCouponService.page(PageQuery.safePageNum(pageNum), PageQuery.safePageSize(pageSize), keyword, status));
    }

    @Operation(summary = "优惠券模板详情")
    @GetMapping("/{id}")
    public Result<AdminCouponVO> detail(@PathVariable Long id) {
        return Result.success(adminCouponService.detail(id));
    }

    @Operation(summary = "新增 / 修改优惠券模板")
    @PostMapping("/save")
    public Result<Long> save(@Valid @RequestBody CouponSaveDTO dto) {
        return Result.success(adminCouponService.save(dto));
    }

    @Operation(summary = "停用 / 启用优惠券模板", description = "status：0 停用 1 启用")
    @PutMapping("/{id}/status")
    public Result<Boolean> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        adminCouponService.changeStatus(id, status);
        return Result.success(Boolean.TRUE);
    }

    @Operation(summary = "删除优惠券模板", description = "已有用户领取的券不可删除，只能停用")
    @DeleteMapping("/{id}")
    public Result<Boolean> delete(@PathVariable Long id) {
        adminCouponService.delete(id);
        return Result.success(Boolean.TRUE);
    }
}
