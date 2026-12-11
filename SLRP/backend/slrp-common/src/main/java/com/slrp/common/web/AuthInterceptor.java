package com.slrp.common.web;

import com.slrp.common.constant.CommonConstants;
import com.slrp.common.context.LoginUser;
import com.slrp.common.context.UserContext;
import com.slrp.common.util.JwtUtils;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录态解析拦截器。
 * <p>生产链路：网关完成 JWT 校验后把身份写入 {@code X-User-Id / X-User-Role / X-User-Name} 头，
 * 业务服直接信任这些头，无需重复验签。</p>
 * <p>开发链路（直连服务端口、不走网关）：请求头里没有身份信息，若同时配置了
 * {@code slrp.jwt.secret}，则回退为自行解析 {@code Authorization: Bearer <token>}。
 * 两条链路共存，既保证了「服务不对外暴露时也能单测」，也保留了网关作为唯一鉴权入口的设计。</p>
 */
@Slf4j
public class AuthInterceptor implements HandlerInterceptor {

    /** 为空表示只信任网关透传头，不做本地兜底解析 */
    private final String jwtSecret;

    public AuthInterceptor(String jwtSecret) {
        this.jwtSecret = jwtSecret == null ? "" : jwtSecret.trim();
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (resolveFromGatewayHeader(request)) {
            return true;
        }
        resolveFromToken(request);
        return true;
    }

    private boolean resolveFromGatewayHeader(HttpServletRequest request) {
        String userId = request.getHeader(CommonConstants.HEADER_USER_ID);
        if (userId == null || userId.isBlank()) {
            return false;
        }
        try {
            UserContext.set(LoginUser.builder()
                    .userId(Long.parseLong(userId.trim()))
                    .username(decodeName(request.getHeader(CommonConstants.HEADER_USER_NAME)))
                    .role(request.getHeader(CommonConstants.HEADER_USER_ROLE))
                    .merchantId(parseLong(request.getHeader(CommonConstants.HEADER_USER_MERCHANT_ID)))
                    .build());
            return true;
        } catch (NumberFormatException e) {
            log.warn("非法用户 ID 请求头：{}", userId);
            return false;
        }
    }

    /** 网关对中文昵称做了 URL 编码，这里还原 */
    private String decodeName(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        try {
            return java.net.URLDecoder.decode(value, java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            return value;
        }
    }

    private void resolveFromToken(HttpServletRequest request) {
        if (jwtSecret.isEmpty()) {
            return;
        }
        String token = request.getHeader(CommonConstants.HEADER_TOKEN);
        if (token == null || token.isBlank()) {
            return;
        }
        Claims claims = JwtUtils.parse(jwtSecret, JwtUtils.stripPrefix(token));
        if (claims == null) {
            return;
        }
        try {
            UserContext.set(LoginUser.builder()
                    .userId(Long.valueOf(claims.getSubject()))
                    .username(claims.get(JwtUtils.CLAIM_USERNAME, String.class))
                    .phone(claims.get(JwtUtils.CLAIM_PHONE, String.class))
                    .role(claims.get(JwtUtils.CLAIM_ROLE, String.class))
                    .merchantId(parseLong(claims.get(JwtUtils.CLAIM_MERCHANT_ID)))
                    .build());
        } catch (Exception e) {
            log.warn("令牌解析后身份构建失败：{}", e.getMessage());
        }
    }

    private Long parseLong(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // Tomcat 线程复用，必须清理，否则会串号
        UserContext.clear();
    }
}
