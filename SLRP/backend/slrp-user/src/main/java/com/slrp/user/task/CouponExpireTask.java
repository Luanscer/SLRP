package com.slrp.user.task;

import com.slrp.common.lock.DistributedLock;
import com.slrp.user.service.CouponService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 优惠券过期处理。
 * <p>每小时把到期但状态仍为「未使用」的用户券置为「已过期」，
 * 避免每次查询券包都要实时比较时间（也让「已过期」筛选走索引）。</p>
 *
 * <p>加分布式锁的理由：多实例部署时两个实例会同时扫到同一批券并各自 UPDATE。
 * 更新语句本身带 {@code status = 0} 条件（幂等），重复执行不会改错数据，
 * 但会在日志里出现「共 N 张」翻倍，且白白多打一轮数据库。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CouponExpireTask {

    private static final String LOCK_KEY = "slrp:lock:coupon-expire";
    private static final Duration LOCK_TTL = Duration.ofMinutes(30);

    private final CouponService couponService;
    private final DistributedLock distributedLock;

    @Scheduled(cron = "0 5 * * * ?")
    public void expire() {
        distributedLock.runWithLock(LOCK_KEY, LOCK_TTL, () -> {
            try {
                int count = couponService.expireCoupons();
                if (count > 0) {
                    log.info("优惠券过期处理完成，共 {} 张", count);
                }
            } catch (Exception e) {
                log.error("优惠券过期处理失败", e);
            }
        });
    }
}
