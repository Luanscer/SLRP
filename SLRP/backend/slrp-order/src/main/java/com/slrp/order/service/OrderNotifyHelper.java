package com.slrp.order.service;

import com.slrp.api.client.UserClient;
import com.slrp.common.result.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 订单相关业务事件 → 站内消息。
 *
 * <p><b>为什么要等事务提交后再发</b>：站内消息是「业务已经成功」的结果，
 * 如果事务里直接调用 Feign，事务回滚时消息已经发出去了，用户会看到一条
 * 「支付成功」但订单其实没成功。这里统一注册到 afterCommit 回调里发送；
 * 发送失败只记日志——通知是旁路，不能反过来把已成功的业务打回滚。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderNotifyHelper {

    private final UserClient userClient;

    public void notifyAfterCommit(Long userId, String title, String content, String link, Long bizId) {
        if (userId == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(userId, title, content, link, bizId);
                }
            });
        } else {
            send(userId, title, content, link, bizId);
        }
    }

    private void send(Long userId, String title, String content, String link, Long bizId) {
        try {
            Result<Boolean> result = userClient.sendNotification(userId, "SYSTEM", title, content, link, bizId);
            if (result == null || !result.isSuccess()) {
                log.warn("站内消息发送失败 userId={} title={} msg={}", userId, title,
                        result == null ? "用户服务无响应" : result.getMessage());
            }
        } catch (Exception e) {
            log.warn("站内消息发送异常 userId={} title={}", userId, title, e);
        }
    }
}
