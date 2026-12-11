package com.slrp.gateway.config;

import com.slrp.common.constant.CommonConstants;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Mono;

/**
 * 限流键解析器
 * <p>
 * 限流维度选择：
 * 1. <b>优先按用户</b>——同一个人换 IP 也很容易（手机流量/WiFi 切换），按用户限流才真正限制住刷单；
 * 2. <b>未登录回落 IP</b>——登录接口本身不需要 token，此时没有用户维度，只能按 IP 防撞库。
 * <p>
 * 注意：这里取的是 {@code X-User-Id} 头，而该头由 {@link com.slrp.gateway.filter.AuthGlobalFilter}
 * 注入（order = -100），限流过滤器在其后执行，所以能拿到已鉴权的用户身份；外部伪造的同名头
 * 已在鉴权过滤器中被清除，因此不能用来绕过限流。
 */
@Configuration
public class RateLimitConfig {

    @Bean
    @Primary
    public KeyResolver userKeyResolver() {
        return exchange -> {
            String userId = exchange.getRequest().getHeaders().getFirst(CommonConstants.HEADER_USER_ID);
            if (userId != null && !userId.isBlank()) {
                return Mono.just("u:" + userId);
            }
            String ip = exchange.getRequest().getRemoteAddress() == null
                    ? "unknown"
                    : exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
            return Mono.just("ip:" + ip);
        };
    }
}
