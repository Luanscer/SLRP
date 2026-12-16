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
}
