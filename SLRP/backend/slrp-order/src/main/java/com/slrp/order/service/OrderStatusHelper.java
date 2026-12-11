package com.slrp.order.service;

import com.slrp.common.enums.OrderStatus;

/**
 * 订单状态展示与能力判定的集中出口。
 *
 * <p>把「这个状态能不能取消、能不能退款、按钮该显示什么文案」收敛到一个类里，
 * 避免前端、controller、service 各自散落一份 if-else 而出现不一致
 * （典型 bug：订单页显示可退款，点了却报「状态不允许」）。</p>
 */
public final class OrderStatusHelper {

    private OrderStatusHelper() {
    }

    public static String text(Integer status) {
        OrderStatus s = OrderStatus.of(status);
        return s == null ? "未知" : switch (s) {
            case UNPAID -> "待支付";
            case PAID -> "待使用";
            case CANCELLED -> "已取消";
            case FINISHED -> "已完成";
            case REVIEWED -> "已评价";
            case REFUNDING -> "退款中";
            case REFUNDED -> "已退款";
        };
    }

    /** 待支付可主动取消 */
    public static boolean cancellable(Integer status) {
        return OrderStatus.of(status) == OrderStatus.UNPAID;
    }

    /** 待使用且场次未开始才可申请退款 */
    public static boolean refundable(Integer status, boolean sessionStarted) {
        return OrderStatus.of(status) == OrderStatus.PAID && !sessionStarted;
    }

    /** 已完成（核销后）可评价 */
    public static boolean reviewable(Integer status) {
        return OrderStatus.of(status) == OrderStatus.FINISHED;
    }

    /** 待使用状态才可核销 */
    public static boolean verifiable(Integer status) {
        return OrderStatus.of(status) == OrderStatus.PAID;
    }
}
