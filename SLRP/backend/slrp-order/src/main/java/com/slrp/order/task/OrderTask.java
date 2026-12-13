package com.slrp.order.task;

import com.slrp.common.lock.DistributedLock;
import com.slrp.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 订单超时取消任务。
 *
 * <p><b>为什么必须有一分钟级的定时任务</b>：用户下单后名额立刻被扣掉，
 * 如果他一直不支付，这个名额就被白白占住，别人买不了。超时取消把名额还回去，
 * 是「场次库存」这种强时效资源的基本保障。</p>
 *
 * <p>取消时只对 {@code markCancelled} 影响行数大于 0 的订单归还库存——
 * 支付回调和本任务会竞争同一个订单，只有真正抢到状态变更的一方才能归还名额，
 * 否则会重复归还导致库存虚增。</p>
 *
 * <p><b>为什么还要加分布式锁</b>：{@code markCancelled} 的条件更新只能保证
 * 「同一订单不会被取消两次」，但两个实例同时扫描仍会重复读同一批订单、
 * 重复发起 Feign 归还请求（归还本身带 {@code remaining + count <= total} 上界保护，
 * 但会白白多打一轮下游）。加锁后同一时刻只有一个实例在扫，另一实例本轮直接跳过，
 * 一分钟后再来，业务上没有任何损失。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTask {

    /** 锁名：带上业务前缀，便于在 redis-cli 里按前缀排查 */
    private static final String LOCK_KEY = "slrp:lock:order-cancel-expired";

    /** 锁 TTL 给到 5 分钟：远大于单批 100 单的耗时，又能在实例被 kill 后自动释放 */
    private static final Duration LOCK_TTL = Duration.ofMinutes(5);

    private final OrderService orderService;
    private final DistributedLock distributedLock;

    /** 每分钟扫描一次。批次上限 100，避免单次事务过大。 */
    @Scheduled(cron = "0 * * * * ?")
    public void cancelExpiredOrders() {
        boolean acquired = distributedLock.runWithLock(LOCK_KEY, LOCK_TTL, () -> {
            try {
                int cancelled = orderService.cancelExpired();
                if (cancelled > 0) {
                    log.info("超时未支付订单已取消，本次处理 {} 单", cancelled);
                }
            } catch (Exception e) {
                // 吞掉异常，否则调度线程会被终止，后续所有任务都不再执行
                log.error("超时订单取消失败", e);
            }
        });
        if (!acquired) {
            log.debug("超时订单取消任务：未抢到锁，本轮跳过（其他实例正在执行）");
        }
    }
}
