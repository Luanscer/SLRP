package com.slrp.user.config;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 密码加密配置。
 * <p>只引入 spring-security-crypto（非整套 Spring Security），
 * 避免自动装配出登录页与过滤器链，同时拿到经过充分验证的 BCrypt 实现。</p>
 */
@Configuration
public class PasswordConfig {

    /**
     * BCrypt 强度 10：单次校验约 60~80ms，对登录接口可接受，
     * 同时把离线爆破成本提高几个数量级。
     */
    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }
}
