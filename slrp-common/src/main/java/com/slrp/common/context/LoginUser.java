package com.slrp.common.context;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前登录用户信息（由网关解析 JWT 后通过请求头透传，业务服务读取）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {

    private Long userId;

    private String username;

    private String phone;

    /** USER / MERCHANT / ADMIN */
    private String role;

    /** 商家 ID（role=MERCHANT 时有效） */
    private Long merchantId;

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public boolean isMerchant() {
        return "MERCHANT".equals(role);
    }
}
