package com.slrp.user.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 登录/注册成功返回体。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginVO {

    private String token;

    private Long userId;

    private String username;

    private String phone;

    private String avatar;

    /** USER / MERCHANT / ADMIN */
    private String role;

    private Long merchantId;

    /** 会员等级 0 普通 1 银卡 2 金卡 3 黑卡 */
    private Integer memberLevel;

    /** 会员折扣率 */
    private BigDecimal discount;

    /** 令牌有效期（秒） */
    private Long expiresIn;
}
