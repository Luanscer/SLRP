package com.slrp.common.context;

import com.slrp.common.result.ResultCode;
import com.slrp.common.exception.BizException;

/**
 * 当前登录用户上下文（ThreadLocal）。
 * <p>由 AuthInterceptor 在请求进入时写入、请求结束时清理。注意：异步线程/线程池中不会自动传递。</p>
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    /** 取当前用户，未登录抛 UNAUTHORIZED */
    public static LoginUser require() {
        LoginUser user = HOLDER.get();
        if (user == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return user;
    }

    /** 取当前用户 ID，未登录抛 UNAUTHORIZED */
    public static Long requireUserId() {
        return require().getUserId();
    }

    /** 取当前用户 ID，未登录返回 null */
    public static Long getUserId() {
        LoginUser user = HOLDER.get();
        return user == null ? null : user.getUserId();
    }

    /** 取当前用户角色，未登录返回 null */
    public static String getRole() {
        LoginUser user = HOLDER.get();
        return user == null ? null : user.getRole();
    }

    public static boolean isAdmin() {
        LoginUser user = HOLDER.get();
        return user != null && user.isAdmin();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
