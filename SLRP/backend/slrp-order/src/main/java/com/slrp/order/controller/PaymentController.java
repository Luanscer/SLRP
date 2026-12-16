package com.slrp.order.controller;

import com.slrp.common.context.UserContext;
import com.slrp.common.result.Result;
import com.slrp.order.entity.Payment;
import com.slrp.order.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 支付接口（模拟支付网关）。
 */
@Tag(name = "支付", description = "模拟支付：发起支付、支付回调")
@RestController
@RequestMapping("/pay")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @Operation(summary = "发起支付", description = "创建支付流水，返回支付单号供前端调回调接口")
    @PostMapping("/{orderId}")
    public Result<Map<String, Object>> create(@PathVariable("orderId") Long orderId) {
        Payment payment = paymentService.createPayment(orderId, UserContext.requireUserId());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("paymentNo", payment.getPaymentNo());
        data.put("orderNo", payment.getOrderNo());
        data.put("amount", payment.getAmount());
        // 真实场景这里返回第三方预支付参数；模拟环境直接给一个回调地址让前端调用
        data.put("mockCallbackUrl", "/pay/callback?paymentNo=" + payment.getPaymentNo());
        return Result.success(data);
    }

    /**
     * 模拟第三方支付成功回调。
     * <p>本平台不接真实第三方，回调由前端登录后发起，因此必须校验
     * 「当前登录用户 == 支付流水所属用户」，否则任何人拿到 paymentNo
     * 都能把别人的订单标记成已支付（越权）。</p>
     */
    @Operation(summary = "支付成功回调（模拟）")
    @PostMapping("/callback")
    public Result<Void> callback(@RequestBody Map<String, String> body) {
        paymentService.paySuccess(body.get("paymentNo"), body.get("tradeNo"),
                UserContext.requireUserId());
        return Result.success();
    }

    @Operation(summary = "查询订单支付流水")
    @GetMapping("/{orderId}/detail")
    public Result<Payment> detail(@PathVariable("orderId") Long orderId) {
        return Result.success(paymentService.findByOrderId(orderId, UserContext.requireUserId()));
    }
}
