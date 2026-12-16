package com.slrp.venue;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 场馆服务启动类。
 * <p>负责门店、体验项目、场次排期与场次级库存，是「防超卖」的核心落点。</p>
 */
@SpringBootApplication(scanBasePackages = {"com.slrp.venue", "com.slrp.common", "com.slrp.api.client.fallback"})
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.slrp.api.client")
@EnableScheduling
@MapperScan("com.slrp.venue.mapper")
public class VenueApplication {

    public static void main(String[] args) {
        SpringApplication.run(VenueApplication.class, args);
    }
}
