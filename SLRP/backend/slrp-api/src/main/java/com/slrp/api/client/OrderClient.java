package com.slrp.api.client;

import com.slrp.api.client.fallback.OrderClientFallbackFactory;
import com.slrp.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 调用 order-service 的 Feign 客户端。
 * <p>venue-service 在门店/项目下线前检查是否还有未完成订单时使用；
 * user-service 在账号注销前检查是否存在进行中订单，并在注销后匿名化订单联系人与评价。</p>
 */
@FeignClient(name = "slrp-order", path = "/inner/order", contextId = "orderClient",
        fallbackFactory = OrderClientFallbackFactory.class)
public interface OrderClient {

    /**
     * 统计某场次下未完成（待支付/待使用/退款中）的订单数。
     * 商家想关闭场次时，若还有有效订单则不允许直接关闭。
     */
    @PostMapping("/count-active-by-session")
    Result<Long> countActiveBySession(@RequestParam("sessionId") Long sessionId);

    /**
     * 统计某项目下未完成订单数（项目下架校验）。
     */
    @PostMapping("/count-active-by-activity")
    Result<Long> countActiveByActivity(@RequestParam("activityId") Long activityId);

    /**
     * 统计某用户进行中的订单数（待支付/待使用/退款中）。
     * 账号注销前校验：有进行中的订单不允许注销。
     */
    @PostMapping("/count-active-by-user")
    Result<Long> countActiveByUser(@RequestParam("userId") Long userId);

    /**
     * 账号注销后的订单侧匿名化：抹掉订单联系人与评价昵称头像。
     */
    @PostMapping("/anonymize-user")
    Result<Integer> anonymizeUser(@RequestParam("userId") Long userId);
}
