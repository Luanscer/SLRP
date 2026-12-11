package com.slrp.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * API 网关
 * <p>
 * 网关是 WebFlux（响应式）技术栈，与业务服务的 Servlet 栈不同，因此这里刻意不引入
 * spring-boot-starter-web —— 一旦引入，Spring Boot 会以 Servlet 容器启动，Gateway 的路由
 * 断言与过滤器全部失效。
 * <p>
 * 职责：
 * 1. 统一入口与路由（按前缀把请求分发到 user / venue / order 三个服务）
 * 2. 统一鉴权（在此处解析 JWT，把 userId/role/merchantId 写进请求头，业务服务不再解析 token）
 * 3. 限流（基于 Redis 令牌桶，按用户/IP 维度）
 * 4. 跨域（前端跨域只需要在网关处理一次，业务服务不必各自配置 CORS）
 */
@SpringBootApplication
@EnableDiscoveryClient
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
