package com.slrp.user.service;

import com.slrp.common.constant.CommonConstants;
import com.slrp.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 令牌版本号服务：让无状态 JWT 具备「即时吊销」能力。
 *
 * <p><b>为什么需要它</b>：JWT 自带 7 天有效期，签发后服务端不再保存任何状态。
 * 账号被停用、用户修改密码、注销账号、绑定商家身份后，旧令牌在有效期内仍可访问，
 * 这是真实业务不能接受的。方案是在 t_user 上维护一个自增的 token_version，
 * 签发时写入 JWT 的 ver claim，网关每次请求比对 Redis 中缓存的当前版本号。</p>
 *
 * <p><b>为什么缓存 Redis 而不是每次查库</b>：网关是每请求都要校验的入口，
 * 查库会把用户库压力放大数十倍；版本号写入/自增时同步刷新缓存即可。</p>
 *
 * <p><b>Redis 故障时放行</b>：与 LoginGuard 同一取舍——缓存不可用宁可短暂
 * 失去吊销能力，也不能因为 Redis 挂掉导致所有人无法访问。（已停用账号仍会被
 * 登录接口拦截，且 HTTP 层的其它鉴权不受影响。）</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenVersionService {

    private final StringRedisTemplate redisTemplate;

    /** 版本号与 JWT 有效期同长，过期后令牌本身也已失效，无需再保留 */
    private static final Duration TTL = Duration.ofDays(8);

    private static String key(Long userId) {
        return CommonConstants.AUTH_VERSION_KEY_PREFIX + userId;
    }

    /**
     * 升级令牌版本：让该用户所有已签发的 JWT 立即失效。
     * <p>同时把新版本写入 Redis；Redis 写失败只记日志，不阻断业务。</p>
     *
     * @param user 已更新 tokenVersion 的用户对象（调用方需先自增并落库）
     * @return 新版本号
     */
    public int bump(User user) {
        int version = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
        version++;
        user.setTokenVersion(version);
        try {
            redisTemplate.opsForValue().set(key(user.getId()), String.valueOf(version), TTL);
        } catch (Exception e) {
            log.warn("写入令牌版本号缓存失败 userId={} err={}", user.getId(), e.getMessage());
        }
        return version;
    }

    /**
     * 登录成功后把当前版本号写入缓存，保证网关侧一定能查到。
     */
    public void refresh(User user) {
        int version = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
        try {
            redisTemplate.opsForValue().set(key(user.getId()), String.valueOf(version), TTL);
        } catch (Exception e) {
            log.warn("刷新令牌版本号缓存失败 userId={} err={}", user.getId(), e.getMessage());
        }
    }
}
