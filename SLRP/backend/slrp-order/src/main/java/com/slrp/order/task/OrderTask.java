package com.slrp.order.task;

import com.slrp.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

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
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTask {

    private final OrderService orderService;

    /** 每分钟扫描一次。批次上限 100，避免单次事务过大。 */
    @Scheduled(cron = "0 * * * * ?")
    public void cancelExpiredOrders() {
        try {
            int cancelled = orderService.cancelExpired();
            if (cancelled > 0) {
                log.info("超时未支付订单已取消，本次处理 {} 单", cancelled);
            }
        } catch (Exception e) {
            // 吞掉异常，否则调度线程会被终止，后续所有任务都不再执行
            log.error("超时订单取消失败", e);
        }
    }
}
