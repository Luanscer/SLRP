package com.slrp.user.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 用户服务自定义配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "slrp")
public class UserProperties {

    private Jwt jwt = new Jwt();

    private Sms sms = new Sms();

    private Security security = new Security();

    @Data
    public static class Jwt {
        private String secret = "slrp-leisure-booking-secret-key-2026-please-change-in-prod";
        private long expireSeconds = 604800L;
        private long refreshExpireSeconds = 2592000L;
    }

    @Data
    public static class Sms {
        /** 模拟验证码（不接真实短信网关） */
        private String mockCode = "123456";
        private long ttlSeconds = 300L;
    }

    @Data
    public static class Security {
        /** 连续登录失败上限 */
        private int maxLoginFail = 5;
        /** 锁定时长（秒） */
        private long lockSeconds = 900L;
    }
}
