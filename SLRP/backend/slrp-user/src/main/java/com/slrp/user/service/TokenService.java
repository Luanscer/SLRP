package com.slrp.user.service;

import com.slrp.common.util.JwtUtils;
import com.slrp.user.config.UserProperties;
import com.slrp.user.dto.LoginVO;
import com.slrp.user.entity.Member;
import com.slrp.user.entity.User;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * 令牌服务：签发与解析。
 * <p>网关用同一密钥校验签名，因此密钥必须通过配置中心/环境变量保持一致。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenService {

    private final UserProperties properties;

    /**
     * 为用户签发令牌并组装登录返回体。
     */
    public LoginVO issue(User user, Member member) {
        UserProperties.Jwt cfg = properties.getJwt();
        String token = JwtUtils.createToken(
                cfg.getSecret(),
                cfg.getExpireSeconds(),
                user.getId(),
                user.getUsername(),
                user.getPhone(),
                user.getRole(),
                user.getMerchantId(),
                user.getTokenVersion() == null ? 0 : user.getTokenVersion()
        );
        return LoginVO.builder()
                .token(token)
                .userId(user.getId())
                .username(user.getUsername())
                .phone(user.getPhone())
                .avatar(user.getAvatar())
                .role(user.getRole())
                .merchantId(user.getMerchantId())
                .memberLevel(member == null ? 0 : member.getLevel())
                .discount(member == null ? BigDecimal.ONE : member.getDiscount())
                .expiresIn(cfg.getExpireSeconds())
                .build();
    }

    /**
     * 解析令牌，失败返回 null。
     */
    public Claims parse(String token) {
        return JwtUtils.parse(properties.getJwt().getSecret(), JwtUtils.stripPrefix(token));
    }
}
