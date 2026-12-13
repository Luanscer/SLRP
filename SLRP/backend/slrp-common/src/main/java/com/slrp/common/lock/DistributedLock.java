package com.slrp.common.lock;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collections;
import java.util.UUID;

/**
 * 基于 Redis 的轻量分布式锁，用于给定时任务做「同一时刻只有一个实例在跑」的互斥。
 *
 * <p><b>为什么需要它</b>：项目里的四个定时任务（超时取消、场次结束、优惠券过期、
 * 本地消息投递）都是 {@code @Scheduled} 单机注解。单实例部署没问题，但微服务的常规做法
 * 是同一服务起多副本，此时每个副本都会各自扫库：轻则重复执行浪费资源
 * （重复投递本地消息会让下游重复累加评分/成长值），重则造成数据错误。
 * Spring 自带的 {@code @Scheduled} 没有集群语义，ShedLock 又要额外依赖，
 * 这里用 Redis 的 {@code SET key value NX PX ttl} 自己实现，几十行就够。</p>
 *
 * <p><b>三个正确性要点</b>：</p>
 * <ol>
 *   <li><b>加锁必须原子</b>：用 {@code SET NX PX} 一条命令完成「不存在则设置 + 设过期」，
 *       不能用「先 get 再 set」，否则两个实例会同时认为自己拿到了锁。</li>
 *   <li><b>解锁必须校验持有者</b>：value 存一个随机 token，解锁时用 Lua 脚本
 *       「先比较 token 再删除」。如果直接 {@code DEL}，会出现这种事故：
 *       实例 A 的任务跑太久超过 TTL 锁自动释放，实例 B 拿到锁，
 *       此时 A 跑完把 B 的锁删了 —— 后续实例 C 又能拿到锁，互斥彻底失效。</li>
 *   <li><b>一定要设过期时间</b>：否则实例在持锁期间被 kill，这把锁就永久存在，
 *       任务再也不会执行（比重复执行更糟）。</li>
 * </ol>
 *
 * <p><b>刻意不做的事</b>：不实现可重入、不实现等待队列、不做 Redlock 多节点。
 * 定时任务的场景是「抢不到就下一轮再来」，不需要排队；单 Redis 实例的可用性
 * 对本课题已经足够，Redlock 会引入额外的部署复杂度却不改变结论。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DistributedLock {

    private final StringRedisTemplate redisTemplate;

    /**
     * 只有 value 与自己持有的 token 一致时才删除，避免误删别人的锁。
     */
    private static final RedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    /**
     * 尝试获取锁，不阻塞。
     *
     * @param key       锁名，建议带上业务前缀，如 {@code slrp:lock:order-task}
     * @param ttl       锁的自动过期时间，必须显著大于任务最长执行时间
     * @return 成功返回持有凭证（解锁时要用），失败返回 null
     */
    public String tryLock(String key, Duration ttl) {
        String token = UUID.randomUUID().toString();
        try {
            Boolean ok = redisTemplate.opsForValue().setIfAbsent(key, token, ttl);
            if (Boolean.TRUE.equals(ok)) {
                return token;
            }
            return null;
        } catch (Exception e) {
            // Redis 不可用时返回 null，任务本轮跳过而不是抛异常打断调度线程。
            // 取舍：宁可少跑一轮，也不要在缓存故障时让四个任务同时无锁并发执行。
            log.warn("获取分布式锁失败 key={} err={}", key, e.getMessage());
            return null;
        }
    }

    /**
     * 释放锁。只释放自己持有的那把。
     */
    public void unlock(String key, String token) {
        if (token == null) {
            return;
        }
        try {
            Long deleted = redisTemplate.execute(UNLOCK_SCRIPT,
                    Collections.singletonList(key), token);
            if (deleted != null && deleted == 0L) {
                // 说明 TTL 已过、锁已被别的实例拿走，属正常现象（任务超时），记 warn 便于排查
                log.warn("释放分布式锁时发现锁已不属于自己 key={}（可能任务执行超过 TTL）", key);
            }
        } catch (Exception e) {
            log.warn("释放分布式锁异常 key={} err={}", key, e.getMessage());
        }
    }

    /**
     * 在锁保护下执行一次任务，拿不到锁直接跳过。
     *
     * <p>这是定时任务的主要用法：把「抢锁 → 执行 → 释放」收敛到一处，
     * 避免每个任务各写一遍 try/finally。</p>
     *
     * @param key  锁名
     * @param ttl  锁过期时间
     * @param task 任务体，抛出的异常由调用方自己决定是否吞掉
     * @return 是否真正执行了任务（false 表示别的实例正在跑或抢锁失败）
     */
    public boolean runWithLock(String key, Duration ttl, Runnable task) {
        String token = tryLock(key, ttl);
        if (token == null) {
            return false;
        }
        try {
            task.run();
            return true;
        } finally {
            unlock(key, token);
        }
    }
}
