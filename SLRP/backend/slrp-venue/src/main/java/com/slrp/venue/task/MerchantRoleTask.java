package com.slrp.venue.task;

import com.slrp.common.lock.DistributedLock;
import com.slrp.venue.service.MerchantService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 商家角色绑定补偿任务。
 *
 * <p>商家入驻审核通过后需要调 user-service 把申请人升级为 MERCHANT，这是一次跨服务调用。
 * 审核结果已经落库，不能因为 user-service 暂时不可用而整体回滚；审核时绑定失败会把
 * {@code t_merchant.role_bound} 留在 0，由本任务每分钟重试，直到绑定成功。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MerchantRoleTask {

    private static final String LOCK_KEY = "slrp:lock:merchant-role-bind";
    private static final Duration LOCK_TTL = Duration.ofMinutes(5);

    private final MerchantService merchantService;
    private final DistributedLock distributedLock;

    @Scheduled(cron = "0 * * * * ?")
    public void compensate() {
        distributedLock.runWithLock(LOCK_KEY, LOCK_TTL, () -> {
            try {
                merchantService.compensateRoleBindings();
            } catch (Exception e) {
                log.error("商家角色绑定补偿任务异常", e);
            }
        });
    }
}
