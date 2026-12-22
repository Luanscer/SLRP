package com.slrp.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户信息（跨服务只读快照）。
 * <p>order-service 校验下单人、venue-service 展示评价人昵称时使用；
 * 只暴露必要字段，不包含密码、盐等敏感信息。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserDTO implements Serializable {

    private Long id;

    private String username;

    private String phone;

    private String avatar;

    /** USER / MERCHANT / ADMIN */
    private String role;

    /** 0 禁用 1 正常 */
    private Integer status;

    /** 商家 ID（入驻审核通过后绑定） */
    private Long merchantId;

    /** 会员等级 0 普通 1 银卡 2 金卡 */
    private Integer memberLevel;

    /** 会员折扣率（0.98 表示 98 折），下单试算时直接乘 */
    private BigDecimal discount;

    /** 累计消费金额 */
    private BigDecimal totalConsume;

    /** 注册时间 */
    private LocalDateTime createTime;
}
