package com.slrp.common.result;

import lombok.Getter;

/**
 * 统一响应码。
 * <p>约定：0 成功；1xxxx 通用错误；2xxxx 用户域；3xxxx 场馆域；4xxxx 交易域。</p>
 */
@Getter
public enum ResultCode {

    SUCCESS(0, "操作成功"),

    /* ---------- 通用 ---------- */
    FAIL(10000, "操作失败"),
    PARAM_ERROR(10001, "参数校验失败"),
    UNAUTHORIZED(10002, "未登录或登录已过期"),
    FORBIDDEN(10003, "无访问权限"),
    NOT_FOUND(10004, "资源不存在"),
    METHOD_NOT_ALLOWED(10005, "请求方式不支持"),
    TOO_MANY_REQUESTS(10006, "请求过于频繁，请稍后再试"),
    SYSTEM_ERROR(10007, "系统繁忙，请稍后再试"),
    DATA_CONFLICT(10008, "数据已变更，请刷新后重试"),

    /* ---------- 用户域 2xxxx ---------- */
    USER_NOT_FOUND(20001, "用户不存在"),
    USER_ALREADY_EXISTS(20002, "该手机号已注册"),
    PASSWORD_ERROR(20003, "手机号或密码错误"),
    ACCOUNT_DISABLED(20004, "账号已被禁用"),
    TOKEN_INVALID(20005, "登录凭证无效"),
    VERIFY_CODE_ERROR(20006, "验证码错误或已过期"),
    COUPON_NOT_AVAILABLE(20007, "优惠券不可用"),
    COUPON_ALREADY_RECEIVED(20008, "该优惠券已领取"),
    COUPON_SOLD_OUT(20009, "优惠券已被领完"),
    COUPON_THRESHOLD_NOT_MET(20010, "未达到优惠券使用门槛"),
    LOGIN_FAIL_LOCKED(20011, "密码错误次数过多，账号已临时锁定，请稍后再试"),

    /* ---------- 场馆域 3xxxx ---------- */
    VENUE_NOT_FOUND(30001, "门店不存在"),
    VENUE_OFFLINE(30002, "门店已下线"),
    ACTIVITY_NOT_FOUND(30003, "体验项目不存在"),
    ACTIVITY_OFFLINE(30004, "体验项目已下架"),
    SESSION_NOT_FOUND(30005, "场次不存在"),
    SESSION_CLOSED(30006, "该场次已停止预约"),
    SESSION_FULL(30007, "该场次名额不足"),
    SESSION_EXPIRED(30008, "该场次已开始或已结束"),
    SESSION_DUPLICATED(30009, "同一时段已存在场次"),
    MERCHANT_NOT_FOUND(30010, "商家不存在"),
    MERCHANT_NOT_APPROVED(30011, "商家尚未通过审核"),
    PEOPLE_COUNT_INVALID(30012, "预约人数不在允许范围内"),

    /* ---------- 交易域 4xxxx ---------- */
    ORDER_NOT_FOUND(40001, "订单不存在"),
    ORDER_STATUS_ERROR(40002, "当前订单状态不支持该操作"),
    ORDER_ALREADY_PAID(40003, "订单已支付，请勿重复支付"),
    ORDER_EXPIRED(40004, "订单已超时取消"),
    ORDER_NOT_OWNER(40005, "无权操作他人订单"),
    PAY_FAILED(40006, "支付失败"),
    REFUND_NOT_ALLOWED(40007, "当前订单不支持退款"),
    REFUND_AMOUNT_ERROR(40008, "退款金额异常"),
    REFUND_AUDIT_REQUIRED(40009, "退款申请审核中"),
    VERIFY_CODE_INVALID(40010, "核销码无效"),
    ORDER_ALREADY_VERIFIED(40011, "订单已核销，请勿重复操作"),
    REVIEW_ALREADY_EXISTS(40012, "该订单已评价"),
    REVIEW_NOT_ALLOWED(40013, "订单未完成，暂不可评价");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
