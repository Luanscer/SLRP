package com.slrp.order.controller;

import com.slrp.common.result.Result;
import com.slrp.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 服务间内部接口（不对网关暴露）。
 *
 * <p>路径与 {@code com.slrp.api.client.OrderClient} 严格对应，改一处必须改另一处。
 * 网关路由里不包含 /inner/**，所以外部无法直接调用。</p>
 */
@Tag(name = "内部-订单", description = "仅供服务间调用")
@RestController
@RequestMapping("/inner/order")
@RequiredArgsConstructor
public class InnerOrderController {

    private final OrderService orderService;

    @Operation(summary = "统计场次下未完成订单数")
    @PostMapping("/count-active-by-session")
    public Result<Long> countActiveBySession(@RequestParam("sessionId") Long sessionId) {
        return Result.success(orderService.countActiveBySession(sessionId));
    }

    @Operation(summary = "统计项目下未完成订单数")
    @PostMapping("/count-active-by-activity")
    public Result<Long> countActiveByActivity(@RequestParam("activityId") Long activityId) {
        return Result.success(orderService.countActiveByActivity(activityId));
    }

    @Operation(summary = "统计用户进行中的订单数（注销前校验）")
    @PostMapping("/count-active-by-user")
    public Result<Long> countActiveByUser(@RequestParam("userId") Long userId) {
        return Result.success(orderService.countActiveByUser(userId));
    }

    @Operation(summary = "账号注销后匿名化订单联系人与评价昵称（仅供用户服务调用）")
    @PostMapping("/anonymize-user")
    public Result<Integer> anonymizeUser(@RequestParam("userId") Long userId) {
        return Result.success(orderService.anonymizeUser(userId));
    }
}
