package com.slrp.common.enums;

import lombok.Getter;

/**
 * 场次状态。
 */
@Getter
public enum SessionStatus {

    /** 可预约 */
    OPEN(1, "开放预约"),

    /** 已满员（由库存扣减触发，仍可能因退单回流） */
    FULL(2, "已满员"),

    /** 已停止预约（商家手动关闭，如场地维修） */
    CLOSED(3, "停止预约"),

    /** 已结束（开场时间已过） */
    FINISHED(4, "已结束");

    private final int code;
    private final String desc;

    SessionStatus(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static SessionStatus of(Integer code) {
        if (code == null) {
            return null;
        }
        for (SessionStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        return null;
    }
}
