package com.slrp.gateway.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 网关自定义配置
 * <p>
 * <b>类名不能叫 GatewayProperties</b>——Spring Cloud Gateway 自己有一个
 * {@code org.springframework.cloud.gateway.config.GatewayProperties}，同名类注册的 bean 名都是
 * {@code gatewayProperties}，启动会直接报
 * {@code BeanDefinitionOverrideException: The bean 'gatewayProperties' ... could not be registered}。
 * 这里改用 SlrpGatewayProperties，bean 名随之变成 slrpGatewayProperties，冲突消失。
 * <p>
 * 白名单放在配置文件而不是硬编码在代码里：上线时临时放开某个接口，改配置重启即可，
 * 不需要重新走一遍打包流程。
 */
@Data
@Component
@ConfigurationProperties(prefix = "slrp.gateway")
public class SlrpGatewayProperties {

    private Jwt jwt = new Jwt();

    /**
     * 无需登录即可访问的路径（Ant 风格），支持 /** 通配。
     */
    private List<String> whitelist = new ArrayList<>();

    /**
     * 是否开启限流。
     */
    private boolean rateLimitEnabled = true;

    @Data
    public static class Jwt {
        /**
         * 与业务服务保持一致的签名密钥。
         */
        private String secret = "slrp-leisure-booking-secret-key-2026-please-change-in-prod";
    }
}
