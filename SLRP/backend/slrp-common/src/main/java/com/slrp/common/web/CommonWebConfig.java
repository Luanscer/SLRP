package com.slrp.common.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 注册登录态与角色校验拦截器。
 * <p>放行 Swagger / OpenAPI 相关路径以及健康检查。</p>
 */
@Configuration
public class CommonWebConfig implements WebMvcConfigurer {

    private static final String[] EXCLUDE_PATTERNS = {
            "/doc.html",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/v3/api-docs/**",
            "/webjars/**",
            "/actuator/**",
            "/error",
            "/favicon.ico"
    };

    /**
     * 各服务在 application.yml 中配置 slrp.jwt.secret。
     * 配置了才能在「绕过网关直连服务」时自行解析令牌；
     * 留空则只信任网关透传头（更安全的部署姿态）。
     */
    @Value("${slrp.jwt.secret:}")
    private String jwtSecret;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 顺序很重要：先恢复登录上下文，再做角色校验
        registry.addInterceptor(new AuthInterceptor(jwtSecret))
                .addPathPatterns("/**")
                .excludePathPatterns(EXCLUDE_PATTERNS)
                .order(0);
        registry.addInterceptor(new RoleInterceptor())
                .addPathPatterns("/**")
                .excludePathPatterns(EXCLUDE_PATTERNS)
                .order(1);
    }
}
