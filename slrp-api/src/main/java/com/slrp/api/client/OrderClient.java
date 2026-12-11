package com.slrp.api.client;

import com.slrp.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 调用 order-service 的 Feign 客户端。
 * <p>venue-service 在门店/项目下线前检查是否还有未完成订单时使用。</p>
 */
@FeignClient(name = "slrp-order", path = "/inner/order", contextId = "orderClient")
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
}
