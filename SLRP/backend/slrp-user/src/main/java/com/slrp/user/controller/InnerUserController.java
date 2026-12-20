package com.slrp.user.controller;

import com.slrp.api.dto.CouponDTO;
import com.slrp.api.dto.UserDTO;
import com.slrp.common.result.Result;
import com.slrp.user.service.CouponService;
import com.slrp.user.service.NotificationService;
import com.slrp.user.service.UserService;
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
import java.util.Map;

/**
 * 内部接口：仅供其他微服务通过 Feign 调用，网关不对外暴露 /inner/**。
 * <p>路径与 slrp-api 中的 {@link com.slrp.api.client.UserClient} 严格对应。</p>
 */
@Tag(name = "内部接口-用户", description = "服务间调用，不对外暴露")
@RestController
@RequestMapping("/inner/user")
@RequiredArgsConstructor
public class InnerUserController {

    private final UserService userService;
    private final CouponService couponService;
    private final NotificationService notificationService;

    @Operation(summary = "按 ID 查询用户")
    @GetMapping("/{id}")
    public Result<UserDTO> getById(@PathVariable("id") Long id) {
        return Result.success(userService.toDTO(userService.getById(id)));
    }

    @Operation(summary = "批量查询用户快照")
    @GetMapping("/batch")
    public Result<Map<Long, UserDTO>> batch(@RequestParam("ids") List<Long> ids) {
        return Result.success(userService.mapByIds(ids));
    }

    @Operation(summary = "校验优惠券可用性")
    @GetMapping("/coupon/check")
    public Result<CouponDTO> checkCoupon(@RequestParam("userCouponId") Long userCouponId,
                                        @RequestParam("userId") Long userId,
                                        @RequestParam("venueId") Long venueId,
                                        @RequestParam("amount") BigDecimal amount) {
        return Result.success(couponService.checkCoupon(userCouponId, userId, venueId, amount));
    }

    @Operation(summary = "核销优惠券")
    @PostMapping("/coupon/use")
    public Result<Boolean> useCoupon(@RequestParam("userCouponId") Long userCouponId,
                                     @RequestParam("userId") Long userId,
                                     @RequestParam("orderNo") String orderNo) {
        return Result.success(couponService.useCoupon(userCouponId, userId, orderNo));
    }

    @Operation(summary = "退回优惠券")
    @PostMapping("/coupon/restore")
    public Result<Boolean> restoreCoupon(@RequestParam("userCouponId") Long userCouponId,
                                         @RequestParam("orderNo") String orderNo) {
        return Result.success(couponService.restoreCoupon(userCouponId, orderNo));
    }

    @Operation(summary = "累计消费金额（会员成长）")
    @PostMapping("/consume")
    public Result<Boolean> addConsume(@RequestParam("userId") Long userId,
                                      @RequestParam("amount") BigDecimal amount) {
        userService.addConsume(userId, amount);
        return Result.success(Boolean.TRUE);
    }

    @Operation(summary = "绑定商家身份（入驻审核通过）")
    @PostMapping("/bind-merchant")
    public Result<Boolean> bindMerchant(@RequestParam("userId") Long userId,
                                        @RequestParam("merchantId") Long merchantId) {
        return Result.success(userService.bindMerchant(userId, merchantId));
    }

    @Operation(summary = "发送站内消息（其他微服务状态变更时调用）")
    @PostMapping("/notification/send")
    public Result<Boolean> sendNotification(@RequestParam("userId") Long userId,
                                            @RequestParam("type") String type,
                                            @RequestParam("title") String title,
                                            @RequestParam("content") String content,
                                            @RequestParam(value = "link", required = false) String link,
                                            @RequestParam(value = "bizId", required = false) Long bizId) {
        notificationService.send(userId, type, title, content, link, bizId);
        return Result.success(Boolean.TRUE);
    }
}
