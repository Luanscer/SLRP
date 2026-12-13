package com.slrp.venue.task;

import com.slrp.common.lock.DistributedLock;
import com.slrp.venue.service.SessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 场次状态维护定时任务。
 *
 * <p>场次状态有两种推进方式：一是用户访问时惰性判断（{@code bookable} 方法），
 * 二是由本任务批量落库。前者保证「看到的都是对的」，后者保证
 * 「商家后台查统计时不把已开场的场次算成在售」。</p>
 *
 * <p>加分布式锁的理由：多实例部署时会重复执行。这个任务本身是幂等的
 * （{@code finishExpiredSessions} 只更新 status 仍为开放且已过开场的行），
 * 重复执行不会写错数据，但会白跑一次全表扫描，且日志里同一时刻出现多条
 * 相同 UPDATE 反而让人怀疑任务有问题。加锁成本极低，顺手做掉。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionTask {

    private static final String LOCK_KEY = "slrp:lock:session-finish-expired";
    private static final Duration LOCK_TTL = Duration.ofMinutes(5);

    private final SessionService sessionService;
    private final DistributedLock distributedLock;

    /**
     * 每分钟把已过开场时间的场次置为「已结束」。
     * <p>选每分钟而非每小时：场次密集时，超过开场时间一小时还显示「可预约」
     * 会直接导致用户下单失败。</p>
     */
    @Scheduled(cron = "0 * * * * ?")
    public void finishExpiredSessions() {
        distributedLock.runWithLock(LOCK_KEY, LOCK_TTL, () -> {
            try {
                sessionService.finishExpiredSessions();
            } catch (Exception e) {
                log.error("场次状态维护任务异常", e);
            }
        });
    }
}
