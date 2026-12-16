package com.slrp.user;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 用户服务启动类。
 */
@SpringBootApplication(scanBasePackages = {"com.slrp.user", "com.slrp.common", "com.slrp.api.client.fallback"})
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.slrp.api.client")
@EnableScheduling
@MapperScan("com.slrp.user.mapper")
public class UserApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserApplication.class, args);
    }
}
