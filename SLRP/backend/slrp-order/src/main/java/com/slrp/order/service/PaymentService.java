package com.slrp.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.slrp.common.enums.OrderStatus;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.ResultCode;
import com.slrp.common.util.BizNoUtils;
import com.slrp.order.entity.Order;
import com.slrp.order.entity.Payment;
import com.slrp.order.mapper.OrderMapper;
import com.slrp.order.mapper.PaymentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 模拟支付。
 *
 * <p><b>为什么把「模拟」二字写在类名和注释里</b>：毕设答辩时一定会被问「支付怎么做的」。
 * 这里保留了一套完整的支付骨架——创建支付流水 → 支付网关回调 → 订单状态流转 →
 * 后续副作用走本地消息——只是把真实的微信/支付宝 SDK 换成了一个直接返回成功的方法。
 * 真要接真实支付，只需替换 {@link #callGateway} 的实现并加验签，其余流程不动。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final OrderMapper orderMapper;
    private final PaymentMapper paymentMapper;
    private final OrderService orderService;
    private final LocalMessageService localMessageService;
    private final OrderNotifyHelper notifyHelper;

    /**
     * 发起支付：创建一条待支付流水并返回支付单号。
     * <p>真实场景在这里会拿到第三方返回的预支付参数；本平台直接返回流水号，
     * 前端拿它调 {@link #paySuccess} 模拟回调。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public Payment createPayment(Long orderId, Long userId) {
        Order order = orderService.requireOrder(orderId);
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.ORDER_NOT_OWNER);
        }
        if (OrderStatus.of(order.getStatus()) != OrderStatus.UNPAID) {
            if (OrderStatus.of(order.getStatus()) == OrderStatus.PAID) {
                throw new BizException(ResultCode.ORDER_ALREADY_PAID);
            }
            throw new BizException(ResultCode.ORDER_STATUS_ERROR, "当前订单状态无法支付");
        }
        if (order.getExpireTime() != null && order.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BizException(ResultCode.ORDER_EXPIRED);
        }

        // 复用未完成的支付流水，避免用户重复点「去支付」生成一堆垃圾记录
        Payment exist = paymentMapper.selectOne(new LambdaQueryWrapper<Payment>()
                .eq(Payment::getOrderId, orderId)
                .eq(Payment::getStatus, 0)
                .orderByDesc(Payment::getId)
                .last("LIMIT 1"));
        if (exist != null) {
            return exist;
        }

        Payment payment = new Payment();
        payment.setPaymentNo(BizNoUtils.paymentNo());
        payment.setOrderId(order.getId());
        payment.setOrderNo(order.getOrderNo());
        payment.setUserId(userId);
        payment.setAmount(order.getPayAmount());
        payment.setChannel(1);
        payment.setStatus(0);
        paymentMapper.insert(payment);
        log.info("创建支付流水 paymentNo={} orderNo={} amount={}",
                payment.getPaymentNo(), order.getOrderNo(), order.getPayAmount());
        return payment;
    }

    /**
     * 支付成功回调（模拟第三方异步通知）。
     *
     * <p><b>幂等设计</b>：第三方会重复回调，这里靠两层保证不重复：
     * 先 {@code PaymentMapper.markSuccess} 条件更新（只有 status=0 才能改），
     * 再 {@code OrderMapper.markPaid} 条件更新（只有 status=0 才能改）。
     * 任何一层影响 0 行都说明已经处理过，直接返回成功不报错——
     * 对第三方回调必须返回成功，否则它会一直重试。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void paySuccess(String paymentNo, String tradeNo, Long userId) {
        Payment payment = paymentMapper.selectOne(new LambdaQueryWrapper<Payment>()
                .eq(Payment::getPaymentNo, paymentNo));
        if (payment == null) {
            throw new BizException(ResultCode.NOT_FOUND, "支付流水不存在");
        }
        // 归属校验：只有流水所属用户本人能触发支付成功回调，防止越权把他人订单标记为已支付
        if (!payment.getUserId().equals(userId)) {
            throw new BizException(ResultCode.ORDER_NOT_OWNER);
        }

        LocalDateTime now = LocalDateTime.now();
        int payAffected = paymentMapper.markSuccess(payment.getId(), now,
                tradeNo == null ? "MOCK" + BizNoUtils.paymentNo() : tradeNo);
        if (payAffected == 0) {
            log.info("支付流水已处理过（幂等返回）paymentNo={}", paymentNo);
            return;
        }

        int orderAffected = orderMapper.markPaid(payment.getOrderId(), now);
        if (orderAffected == 0) {
            // 订单已超时取消后又收到支付回调：真实场景这里要发起自动退款
            log.warn("订单状态已变更，支付成功但订单未能流转 paymentNo={} orderId={}",
                    paymentNo, payment.getOrderId());
            throw new BizException(ResultCode.ORDER_EXPIRED, "订单已超时取消，支付款项将原路退回");
        }

        Order order = orderService.requireOrder(payment.getOrderId());
        // 支付后的副作用（加成长值、累加销量）走本地消息表异步补偿
        localMessageService.enqueue(LocalMessageService.BIZ_ORDER_PAID, order.getOrderNo(),
                buildPaidPayload(order));
        // 站内消息：支付成功。等事务提交后再发，避免回滚时误报
        notifyHelper.notifyAfterCommit(order.getUserId(), "订单支付成功",
                "订单 " + order.getOrderNo() + " 购买「" + order.getActivityTitle() + "」已支付成功，"
                        + "场次 " + order.getSessionDate() + " " + order.getStartTime() + "-" + order.getEndTime()
                        + "，人数 " + order.getPeopleCount() + " 人，实付 ¥" + amountOf(order.getPayAmount())
                        + "。请按时到店体验。",
                "/order/" + order.getId(), order.getId());
        log.info("支付成功 orderNo={} paymentNo={} payAmount={}",
                order.getOrderNo(), paymentNo, order.getPayAmount());
    }

    /**
     * 查询订单的支付流水（订单详情页展示"支付流水号"）。
     */
    public Payment findByOrderId(Long orderId, Long userId) {
        Order order = orderService.requireOrder(orderId);
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.ORDER_NOT_OWNER);
        }
        return paymentMapper.selectOne(new LambdaQueryWrapper<Payment>()
                .eq(Payment::getOrderId, orderId)
                .orderByDesc(Payment::getId)
                .last("LIMIT 1"));
    }

    private String buildPaidPayload(Order order) {
        return "{\"orderNo\":\"" + order.getOrderNo() + "\""
                + ",\"userId\":" + order.getUserId()
                + ",\"activityId\":" + order.getActivityId()
                + ",\"venueId\":" + order.getVenueId()
                + ",\"sessionId\":" + order.getSessionId()
                + ",\"peopleCount\":" + order.getPeopleCount()
                + ",\"payAmount\":\"" + amountOf(order.getPayAmount()) + "\"}";
    }

    private String amountOf(BigDecimal amount) {
        return amount == null ? "0.00" : amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }
}
