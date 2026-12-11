package com.slrp.common.exception;

import com.slrp.common.result.ResultCode;
import lombok.Getter;

import java.io.Serial;

/**
 * 业务异常。由全局异常处理器捕获并转换为统一响应体。
 */
@Getter
public class BizException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 业务错误码 */
    private final int code;

    public BizException(String message) {
        super(message);
        this.code = ResultCode.FAIL.getCode();
    }

    public BizException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.code = resultCode.getCode();
    }

    public BizException(ResultCode resultCode, String message) {
        super(message);
        this.code = resultCode.getCode();
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    /* ---------------- 断言便捷方法 ---------------- */

    public static void isTrue(boolean condition, ResultCode resultCode) {
        if (!condition) {
            throw new BizException(resultCode);
        }
    }

    public static void isTrue(boolean condition, ResultCode resultCode, String message) {
        if (!condition) {
            throw new BizException(resultCode, message);
        }
    }

    public static void notNull(Object obj, ResultCode resultCode) {
        if (obj == null) {
            throw new BizException(resultCode);
        }
    }

    public static <T> T requireNonNull(T obj, ResultCode resultCode) {
        if (obj == null) {
            throw new BizException(resultCode);
        }
        return obj;
    }

    public static <T> T requireNonNull(T obj, ResultCode resultCode, String message) {
        if (obj == null) {
            throw new BizException(resultCode, message);
        }
        return obj;
    }
}
