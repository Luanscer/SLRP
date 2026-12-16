package com.slrp.user.task;

import com.slrp.common.lock.DistributedLock;
import com.slrp.user.service.ReminderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 开售提醒发送任务。
 * <p>每分钟扫描一次：找出「今天正好进入可订窗口第一天」的订阅，生成站内消息。
 * 用条件更新（notified 0→1）保证不重复发送，再加分布式锁避免多实例空转。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReminderNotifyTask {

    private static final String LOCK_KEY = "slrp:lock:sale-reminder";
    private static final Duration LOCK_TTL = Duration.ofMinutes(30);

    private final ReminderService reminderService;
    private final DistributedLock distributedLock;

    @Scheduled(cron = "0 * * * * ?")
    public void notifyDue() {
        distributedLock.runWithLock(LOCK_KEY, LOCK_TTL, () -> {
            try {
                int count = reminderService.dispatchDue();
                if (count > 0) {
                    log.info("开售提醒发送完成，共 {} 条", count);
                }
            } catch (Exception e) {
                log.error("开售提醒发送失败", e);
            }
        });
    }
}
