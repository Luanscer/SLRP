package com.slrp.common.constant;

/**
 * 全局常量。
 */
public final class CommonConstants {

    private CommonConstants() {
    }

    /** 请求头：访问令牌 */
    public static final String HEADER_TOKEN = "Authorization";

    /** 令牌前缀 */
    public static final String TOKEN_PREFIX = "Bearer ";

    /** 请求头：网关透传的用户 ID */
    public static final String HEADER_USER_ID = "X-User-Id";

    /** 请求头：网关透传的用户角色 */
    public static final String HEADER_USER_ROLE = "X-User-Role";

    /** 请求头：网关透传的用户名 */
    public static final String HEADER_USER_NAME = "X-User-Name";

    /** 请求头：网关透传的商家 ID（商家账号才有） */
    public static final String HEADER_USER_MERCHANT_ID = "X-Merchant-Id";

    /** 请求头：链路追踪 ID */
    public static final String HEADER_TRACE_ID = "X-Trace-Id";

    /** 角色：普通用户 */
    public static final String ROLE_USER = "USER";

    /** 角色：商家 */
    public static final String ROLE_MERCHANT = "MERCHANT";

    /** 角色：平台管理员 */
    public static final String ROLE_ADMIN = "ADMIN";

    /** 令牌版本号缓存键前缀：slrp:auth:ver:{userId}，值为该用户当前有效的令牌版本号 */
    public static final String AUTH_VERSION_KEY_PREFIX = "slrp:auth:ver:";

    /** 逻辑删除：未删除 */
    public static final int NOT_DELETED = 0;

    /** 逻辑删除：已删除 */
    public static final int DELETED = 1;

    /** 通用启用状态 */
    public static final int STATUS_ENABLED = 1;

    /** 通用禁用状态 */
    public static final int STATUS_DISABLED = 0;

    /** 可下单窗口：含今天在内共 14 天（今天 ~ today+13） */
    public static final int BOOKING_WINDOW_DAYS = 14;

    /** 未开售但可订阅提醒的天数：紧接可下单窗口之后的 7 天 */
    public static final int SALE_REMIND_DAYS = 7;

    /** 日历向前展示的天数（前天、昨天） */
    public static final int CALENDAR_PAST_DAYS = 2;

    /** 日历向后展示的天数（今天起 35 天 = 5 周：14 可订 + 7 待开售 + 14 未知） */
    public static final int CALENDAR_FUTURE_DAYS = 35;

    /** 日历总格数 = 2 + 35 = 37 */
    public static final int CALENDAR_TOTAL_DAYS = CALENDAR_PAST_DAYS + CALENDAR_FUTURE_DAYS;
}
