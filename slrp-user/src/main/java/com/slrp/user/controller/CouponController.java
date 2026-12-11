package com.slrp.user.controller;

import com.slrp.common.context.UserContext;
import com.slrp.common.result.Result;
import com.slrp.user.dto.CouponVO;
import com.slrp.user.entity.Coupon;
import com.slrp.user.service.CouponService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * 优惠券接口（C 端）。
 */
@Tag(name = "优惠券", description = "领券 / 我的券包 / 试算")
@RestController
@RequestMapping("/coupon")
@RequiredArgsConstructor
public class CouponController {

    private final CouponService couponService;

    @Operation(summary = "可领取的优惠券列表", description = "venueId 可选，传入后返回该门店可用券")
    @GetMapping("/available")
    public Result<List<Coupon>> available(@RequestParam(required = false) Long venueId) {
        return Result.success(couponService.listAvailable(venueId));
    }

    @Operation(summary = "领取优惠券")
    @PostMapping("/{couponId}/receive")
    public Result<Long> receive(@PathVariable Long couponId) {
        return Result.success(couponService.receive(UserContext.requireUserId(), couponId));
    }

    @Operation(summary = "我的券包", description = "status 可选：0 未使用 1 已使用 2 已过期")
    @GetMapping("/mine")
    public Result<List<CouponVO>> mine(@RequestParam(required = false) Integer status) {
        return Result.success(couponService.myCouponViews(UserContext.requireUserId(), status));
    }

    @Operation(summary = "下单试算：校验优惠券并返回抵扣金额")
    @GetMapping("/preview")
    public Result<BigDecimal> preview(@RequestParam Long userCouponId,
                                      @RequestParam Long venueId,
                                      @RequestParam BigDecimal amount) {
        var coupon = couponService.checkCoupon(userCouponId, UserContext.requireUserId(), venueId, amount);
        return Result.success(couponService.calculateDiscount(coupon, amount));
    }
}
