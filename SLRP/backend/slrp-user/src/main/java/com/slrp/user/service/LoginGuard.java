package com.slrp.user.service;

import com.slrp.common.exception.BizException;
import com.slrp.common.result.ResultCode;
import com.slrp.user.config.UserProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 登录失败次数限制（防暴力破解）。
 * <p>此前 {@code slrp.security.max-login-fail / lock-seconds} 两个配置项只存在于
 * application.yml 与 {@link UserProperties}，没有任何代码引用，等于没有防护。
 * 本类把它们真正接上。</p>
 *
 * <p>设计要点：</p>
 * <ul>
 *   <li><b>两级 key</b>：{@code slrp:login:fail:{phone}} 记录连续失败次数（TTL 为锁定时长，
 *       成功即删，所以「连续」语义靠自动过期实现，无需定时任务清理）；
 *       {@code slrp:login:lock:{phone}} 是锁定标记，达阈值才写。</li>
 *   <li><b>按手机号而非按 IP</b>：撞库者换 IP 很容易，但目标账号是固定的；
 *       锁账号才能真正把暴力破解的尝试次数压下来。</li>
 *   <li><b>不区分「用户不存在」与「密码错误」</b>：两者都计入失败次数并返回同一个
 *       {@link ResultCode#PASSWORD_ERROR}，避免通过错误信息差异枚举已注册手机号。</li>
 *   <li><b>验证码登录同样计数</b>：6 位数字验证码只有 100 万种可能，若不限次数，
 *       脚本在有效期内可以撞开。</li>
 *   <li><b>Redis 故障时放行</b>：{@link #isLocked} 内部 catch 异常返回未锁定。
 *       宁可暂时失去这层防护，也不能因为缓存挂掉导致所有人无法登录
 *       （保护可用性优先于保护这一项非核心安全属性）。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoginGuard {

    private final StringRedisTemplate redisTemplate;
    private final UserProperties properties;

    private static final String FAIL_KEY = "slrp:login:fail:";
    private static final String LOCK_KEY = "slrp:login:lock:";

    private int maxFail() {
        int v = properties.getSecurity().getMaxLoginFail();
        return v > 0 ? v : 5;
    }

    private long lockSeconds() {
        long v = properties.getSecurity().getLockSeconds();
        return v > 0 ? v : 900L;
    }

    /**
     * 登录前检查是否处于锁定期。
     *
     * @throws BizException 已锁定
     */
    public void assertNotLocked(String phone) {
        Long remain = remainLockSeconds(phone);
        if (remain != null && remain > 0) {
            long minutes = Math.max(1, (remain + 59) / 60);
            throw new BizException(ResultCode.LOGIN_FAIL_LOCKED,
                    "密码错误次数过多，账号已锁定，请 " + minutes + " 分钟后再试");
        }
    }

    /**
     * 剩余锁定秒数，未锁定返回 null。
     */
    public Long remainLockSeconds(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        try {
            Long ttl = redisTemplate.getExpire(LOCK_KEY + phone);
            if (ttl != null && ttl > 0) {
                return ttl;
            }
            return null;
        } catch (Exception e) {
            // Redis 不可用时不阻断登录，只记录日志
            log.warn("检查登录锁定状态失败，本次放行 phone={} err={}", phone, e.getMessage());
            return null;
        }
    }

    /**
     * 记录一次登录失败。达到阈值时写入锁定标记。
     *
     * @return 当前连续失败次数（异常或空手机号返回 0）
     */
    public int onLoginFail(String phone) {
        if (phone == null || phone.isBlank()) {
            return 0;
        }
        try {
            String key = FAIL_KEY + phone;
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                // 第一次失败才设置过期，保证窗口从本轮首次失败开始计算
                redisTemplate.expire(key, Duration.ofSeconds(lockSeconds()));
            }
            int c = count == null ? 0 : count.intValue();
            if (c >= maxFail()) {
                redisTemplate.opsForValue().set(LOCK_KEY + phone, "1",
                        Duration.ofSeconds(lockSeconds()));
                redisTemplate.delete(key);
                log.warn("账号连续登录失败 {} 次，已锁定 {} 秒 phone={}", c, lockSeconds(), phone);
            } else {
                log.info("登录失败计数 phone={} 次数={}/{}", phone, c, maxFail());
            }
            return c;
        } catch (Exception e) {
            log.warn("记录登录失败次数异常 phone={} err={}", phone, e.getMessage());
            return 0;
        }
    }

    /**
     * 连续失败上限，供调用方计算「还可尝试几次」的提示文案。
     */
    public int maxLoginFail() {
        return maxFail();
    }

    /**
     * 登录成功后清空计数与锁定标记。
     */
    public void onLoginSuccess(String phone) {
        if (phone == null || phone.isBlank()) {
            return;
        }
        try {
            redisTemplate.delete(FAIL_KEY + phone);
            redisTemplate.delete(LOCK_KEY + phone);
        } catch (Exception e) {
            log.warn("清理登录失败计数异常 phone={} err={}", phone, e.getMessage());
        }
    }
}
