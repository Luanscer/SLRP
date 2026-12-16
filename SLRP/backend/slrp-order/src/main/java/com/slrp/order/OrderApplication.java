package com.slrp.order;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 交易服务启动类。
 * <p>负责下单、支付、超时取消、退款、核销、评价全链路，
 * 通过 Feign 调用 venue-service 扣减场次库存、调用 user-service 核销优惠券。</p>
 */
@SpringBootApplication(scanBasePackages = {"com.slrp.order", "com.slrp.common", "com.slrp.api.client.fallback"})
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.slrp.api.client")
@EnableScheduling
@MapperScan("com.slrp.order.mapper")
public class OrderApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderApplication.class, args);
    }
}
