package com.slrp.common.enums;

import lombok.Getter;

/**
 * 订单状态机。
 * <pre>
 * 0 待支付 --支付--> 1 待使用 --核销--> 3 已完成 --评价--> 4 已评价
 * 0 待支付 --超时/用户取消--> 2 已取消
 * 1 待使用 --申请退款--> 5 退款中 --商家同意--> 6 已退款
 * 5 退款中 --商家驳回--> 1 待使用
 * 0 待支付 --拼场流团--> 6 已退款
 * </pre>
 */
@Getter
public enum OrderStatus {

    UNPAID(0, "待支付"),
    PAID(1, "待使用"),
    CANCELLED(2, "已取消"),
    FINISHED(3, "已完成"),
    REVIEWED(4, "已评价"),
    REFUNDING(5, "退款中"),
    REFUNDED(6, "已退款");

    private final int code;
    private final String desc;

    OrderStatus(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static OrderStatus of(Integer code) {
        if (code == null) {
            return null;
        }
        for (OrderStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        return null;
    }

    /** 是否为终态（终态订单不再允许任何状态流转） */
    public boolean isFinal() {
        return this == CANCELLED || this == FINISHED || this == REVIEWED || this == REFUNDED;
    }
}
