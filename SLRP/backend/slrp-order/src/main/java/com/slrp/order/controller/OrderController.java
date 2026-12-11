package com.slrp.order.controller;

import com.slrp.common.context.UserContext;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.order.dto.OrderCreateDTO;
import com.slrp.order.dto.OrderPreviewVO;
import com.slrp.order.dto.OrderQuery;
import com.slrp.order.dto.OrderVO;
import com.slrp.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * C 端订单接口。
 */
@Tag(name = "订单", description = "下单、支付、取消、查询")
@RestController
@RequestMapping("/order")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @Operation(summary = "下单前试算金额", description = "返回原价、会员折扣、券抵扣、实付与退改说明")
    @GetMapping("/preview")
    public Result<OrderPreviewVO> preview(@RequestParam("sessionId") Long sessionId,
                                          @RequestParam(value = "peopleCount", defaultValue = "1") Integer peopleCount,
                                          @RequestParam(value = "userCouponId", required = false) Long userCouponId) {
        return Result.success(orderService.preview(UserContext.requireUserId(),
                sessionId, peopleCount, userCouponId));
    }

    @Operation(summary = "创建订单")
    @PostMapping
    public Result<OrderVO> create(@Valid @RequestBody OrderCreateDTO dto) {
        return Result.success(orderService.create(UserContext.requireUserId(), dto));
    }

    @Operation(summary = "我的订单分页")
    @GetMapping("/page")
    public Result<PageResult<OrderVO>> page(OrderQuery query) {
        return Result.success(orderService.pageByUser(UserContext.requireUserId(), query));
    }

    @Operation(summary = "订单详情")
    @GetMapping("/{orderId}")
    public Result<OrderVO> detail(@PathVariable("orderId") Long orderId) {
        return Result.success(orderService.detail(orderId,
                UserContext.requireUserId(), UserContext.isAdmin()));
    }

    @Operation(summary = "订单详情（按订单号）", description = "支付完成页/核销页跳转用")
    @GetMapping("/no/{orderNo}")
    public Result<OrderVO> detailByNo(@PathVariable("orderNo") String orderNo) {
        var order = orderService.requireByOrderNo(orderNo);
        return Result.success(orderService.detail(order.getId(),
                UserContext.requireUserId(), UserContext.isAdmin()));
    }

    @Operation(summary = "取消订单", description = "仅待支付订单可取消，取消后归还名额")
    @PutMapping("/{orderId}/cancel")
    public Result<Void> cancel(@PathVariable("orderId") Long orderId,
                               @RequestParam(value = "reason", required = false) String reason) {
        orderService.cancel(orderId, UserContext.requireUserId(), UserContext.isAdmin(), reason);
        return Result.success();
    }
}
