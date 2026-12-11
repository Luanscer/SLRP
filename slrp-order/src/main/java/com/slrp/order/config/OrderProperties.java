package com.slrp.order.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 交易域业务参数。
 * <p>把「支付超时 15 分钟」「单笔最多 20 人」这类易变数字放进配置，
 * 改策略不用改代码。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "slrp")
public class OrderProperties {

    private Jwt jwt = new Jwt();

    private Order order = new Order();

    private Refund refund = new Refund();

    @Data
    public static class Jwt {
        private String secret;
        private Long expireSeconds;
    }

    @Data
    public static class Order {
        /** 下单后多少分钟内必须完成支付 */
        private Integer payTimeoutMinutes = 15;

        /** 单笔订单最多预约人数 */
        private Integer maxPeoplePerOrder = 20;

        /** 是否开启拼场成团 */
        private Boolean groupEnabled = false;

        /** 会员等级折扣（由 user-service 提供，此处仅兜底默认值） */
        private BigDecimal defaultDiscount = BigDecimal.ONE;
    }

    @Data
    public static class Refund {
        /** 退款申请超过该小时数未处理，视为自动通过（模拟场景用） */
        private Integer autoApproveHours = 48;
    }
}
