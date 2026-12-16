package com.slrp.common.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 工具类（jjwt 0.12.x API）。
 * <p>令牌载荷约定：sub=userId，claim 中携带 username/phone/role/merchantId。</p>
 */
@Slf4j
public final class JwtUtils {

    private JwtUtils() {
    }

    public static final String CLAIM_USERNAME = "username";
    public static final String CLAIM_PHONE = "phone";
    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_MERCHANT_ID = "merchantId";
    /** 令牌版本号：与 t_user.token_version 一致，不一致即视为已被吊销 */
    public static final String CLAIM_TOKEN_VERSION = "ver";

    /**
     * 生成密钥。HS256 要求密钥长度不小于 256 bit（32 字节），不足时右侧补零。
     */
    public static SecretKey buildKey(String secret) {
        byte[] raw = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (raw.length < 32) {
            byte[] padded = new byte[32];
            System.arraycopy(raw, 0, padded, 0, raw.length);
            raw = padded;
        }
        return Keys.hmacShaKeyFor(raw);
    }

    /**
     * 签发令牌。
     *
     * @param secret     签名密钥
     * @param expireSecs 有效期（秒）
     */
    public static String createToken(String secret, long expireSecs, Long userId, String username,
                                     String phone, String role, Long merchantId) {
        return createToken(secret, expireSecs, userId, username, phone, role, merchantId, 0);
    }

    /**
     * 签发令牌（带令牌版本号）。
     * <p>版本号写入 {@code ver} claim，网关校验时与 Redis 中该用户当前的版本号比对；
     * 停用 / 改密 / 注销 / 绑定商家身份时版本号自增，旧令牌立即失效。</p>
     */
    public static String createToken(String secret, long expireSecs, Long userId, String username,
                                     String phone, String role, Long merchantId, int tokenVersion) {
        long now = System.currentTimeMillis();
        Map<String, Object> claims = new HashMap<>(8);
        claims.put(CLAIM_USERNAME, username);
        claims.put(CLAIM_PHONE, phone);
        claims.put(CLAIM_ROLE, role);
        claims.put(CLAIM_TOKEN_VERSION, tokenVersion);
        if (merchantId != null) {
            claims.put(CLAIM_MERCHANT_ID, merchantId);
        }
        return Jwts.builder()
                .claims(claims)
                .subject(String.valueOf(userId))
                .issuedAt(new Date(now))
                .expiration(new Date(now + expireSecs * 1000L))
                .signWith(buildKey(secret))
                .compact();
    }

    /**
     * 解析并校验令牌。
     *
     * @return 载荷；令牌非法或过期时返回 null（调用方按未登录处理）
     */
    public static Claims parse(String secret, String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            return Jwts.parser()
                    .verifyWith(buildKey(secret))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception e) {
            log.debug("JWT 解析失败：{}", e.getMessage());
            return null;
        }
    }

    /** 去掉可能存在的 "Bearer " 前缀 */
    public static String stripPrefix(String token) {
        if (token == null) {
            return null;
        }
        String t = token.trim();
        if (t.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return t.substring(7).trim();
        }
        return t;
    }
}
