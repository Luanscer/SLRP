package com.slrp.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.ResultCode;
import com.slrp.user.config.UserProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * 验证码服务。
 * <p>毕设环境不接真实短信网关，验证码固定为配置中的 mock-code（默认 123456），
 * 但仍写入 Redis 并校验有效期，保留完整的「发送—校验—消费」流程，
 * 后续接入真实网关只需替换 {@link #doSend} 的实现。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsService {

    private final StringRedisTemplate redisTemplate;
    private final UserProperties properties;

    private static final String CODE_KEY = "slrp:sms:code:";
    private static final String SEND_LIMIT_KEY = "slrp:sms:limit:";
    /** 同一手机号发送间隔（秒） */
    private static final long SEND_INTERVAL_SECONDS = 60L;

    /**
     * 发送验证码。
     *
     * @param scene 场景标识（register / login / reset）
     */
    public void sendCode(String phone, String scene) {
        String limitKey = SEND_LIMIT_KEY + scene + ":" + phone;
        Boolean first = redisTemplate.opsForValue().setIfAbsent(limitKey, "1", SEND_INTERVAL_SECONDS, TimeUnit.SECONDS);
        if (Boolean.FALSE.equals(first)) {
            throw new BizException(ResultCode.TOO_MANY_REQUESTS, "验证码发送过于频繁，请 60 秒后再试");
        }

        String code = properties.getSms().getMockCode();
        String key = CODE_KEY + scene + ":" + phone;
        redisTemplate.opsForValue().set(key, code, Duration.ofSeconds(properties.getSms().getTtlSeconds()));
        doSend(phone, code);
    }

    /**
     * 校验验证码。校验通过后立即删除，保证一次性消费。
     */
    public void verifyCode(String phone, String scene, String code) {
        String key = CODE_KEY + scene + ":" + phone;
        String cached = redisTemplate.opsForValue().get(key);
        if (cached == null) {
            throw new BizException(ResultCode.VERIFY_CODE_ERROR, "验证码已过期，请重新获取");
        }
        if (!cached.equals(code)) {
            throw new BizException(ResultCode.VERIFY_CODE_ERROR);
        }
        redisTemplate.delete(key);
    }

    /**
     * 真实网关接入点。当前仅打印日志。
     */
    private void doSend(String phone, String code) {
        log.info("[模拟短信] 手机号 {} 验证码 {}（未接真实网关）", phone, code);
    }
}
