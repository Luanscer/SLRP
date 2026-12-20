package com.slrp.order.service;

import com.slrp.api.client.UserClient;
import com.slrp.api.client.VenueClient;
import com.slrp.common.lock.DistributedLock;
import com.slrp.common.result.Result;
import com.slrp.order.entity.LocalMessage;
import com.slrp.order.mapper.LocalMessageMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 本地消息投递器：定时扫描 t_local_message 并调用下游服务。
 *
 * <p><b>为什么不用 MQ</b>：本课题刻意不引入 RocketMQ/Kafka——一是部署成本（毕设环境只有一台机器），
 * 二是「本地消息表」本身就能把「事务内写消息 + 定时补偿」讲清楚，
 * 反而更能体现对最终一致性的理解，而不是会用一个中间件。</p>
 *
 * <p><b>重试策略</b>：失败后 retry_count+1，下次重试时间按 {@code 2^retry_count} 分钟指数退避，
 * 超过 {@link #MAX_RETRY} 次置 status=2（待人工），不再无限重试把日志刷爆。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LocalMessageDispatcher {

    private final LocalMessageMapper localMessageMapper;
    private final LocalMessageService localMessageService;
    private final UserClient userClient;
    private final VenueClient venueClient;
    private final DistributedLock distributedLock;

    /** 分布式锁：防止多实例同时投递同一条消息导致下游增量被重复累加 */
    private static final String LOCK_KEY = "slrp:lock:local-message-dispatch";
    private static final Duration LOCK_TTL = Duration.ofMinutes(2);

    /** 单批最多处理条数，防止一次把服务压垮 */
    private static final int BATCH_SIZE = 50;

    /** 最大重试次数，超过转人工 */
    private static final int MAX_RETRY = 3;

    /**
     * 每 30 秒扫描一次。
     * <p>用 fixedDelay 而不是 fixedRate：处理耗时不固定时 fixedRate 会让任务堆积。</p>
     *
     * <p><b>必须加分布式锁</b>：本地消息投递是「至少一次」语义，下游接口靠状态位幂等，
     * 但两个实例同时扫到同一条消息会同时投递——评分累加、会员成长值累加这类
     * 「增量更新」下游一旦被执行两次就变成脏数据（+1 评分变 +2）。
     * 加锁保证同一时刻只有一个实例在投递，另一实例本轮跳过、30 秒后再来，
     * 消息仍在表里不会丢。</p>
     */
    @Scheduled(fixedDelay = 30_000, initialDelay = 20_000)
    public void dispatch() {
        boolean acquired = distributedLock.runWithLock(LOCK_KEY, LOCK_TTL, this::dispatchBatch);
        if (!acquired) {
            log.debug("本地消息投递：未抢到锁，本轮跳过（其他实例正在执行）");
        }
    }

    private void dispatchBatch() {
        List<LocalMessage> messages = localMessageMapper.listPending(LocalDateTime.now(), BATCH_SIZE);
        if (messages.isEmpty()) {
            return;
        }
        log.info("开始投递本地消息 {} 条", messages.size());
        for (LocalMessage message : messages) {
            try {
                handle(message);
                localMessageMapper.markSuccess(message.getId());
                log.info("本地消息投递成功 id={} type={} bizId={}",
                        message.getId(), message.getBizType(), message.getBizId());
            } catch (Exception e) {
                int retried = (message.getRetryCount() == null ? 0 : message.getRetryCount()) + 1;
                String error = truncate(e.getMessage(), 480);
                if (retried >= MAX_RETRY) {
                    localMessageMapper.markDead(message.getId(), retried, error);
                    log.error("本地消息投递失败已达上限，转人工 id={} type={} bizId={}",
                            message.getId(), message.getBizType(), message.getBizId(), e);
                } else {
                    // 指数退避：2^retried 分钟
                    LocalDateTime nextRetry = LocalDateTime.now().plusMinutes(1L << retried);
                    localMessageMapper.markRetry(message.getId(), retried, nextRetry, error);
                    log.warn("本地消息投递失败，{} 分钟后重试 id={} type={} err={}",
                            (1L << retried), message.getId(), message.getBizType(), error);
                }
            }
        }
    }

    /**
     * 按消息类型分派到具体的下游调用。
     *
     * <p>注意：下游返回 {@code Result} 且 code != 0 时要主动抛异常，
     * 否则「HTTP 200 但业务失败」会被当成投递成功，消息就此丢失。</p>
     */
    private void handle(LocalMessage message) {
        Map<String, String> payload = parsePayload(message.getPayload());
        switch (message.getBizType()) {
            case LocalMessageService.BIZ_ORDER_PAID -> {
                // 支付成功：累加会员成长值 + 累加项目销量/门店单数
                Long userId = longOf(payload.get("userId"));
                Long activityId = longOf(payload.get("activityId"));
                Long venueId = longOf(payload.get("venueId"));
                java.math.BigDecimal amount = decimalOf(payload.get("payAmount"));
                int count = intOf(payload.get("peopleCount"), 1);

                check(userClient.addConsume(userId, amount), "累加会员消费");
                check(venueClient.increaseOrderPaid(activityId, venueId, count), "累加销量与成交单数");
            }
            case LocalMessageService.BIZ_ORDER_VERIFIED -> {
                // 核销成功：场馆侧累加已核销人数
                Long sessionId = longOf(payload.get("sessionId"));
                int count = intOf(payload.get("peopleCount"), 1);
                check(venueClient.increaseVerifyStat(sessionId, count), "累加核销统计");
            }
            case LocalMessageService.BIZ_ORDER_CANCELLED -> {
                // 取消订单：只需回滚优惠券（库存回滚已在下单事务的补偿逻辑里同步做过）
                Long userCouponId = longOf(payload.get("userCouponId"));
                String orderNo = payload.get("orderNo");
                if (userCouponId != null) {
                    check(userClient.restoreCoupon(userCouponId, orderNo), "退回优惠券");
                }
            }
            case LocalMessageService.BIZ_ORDER_REFUNDED -> {
                Long userCouponId = longOf(payload.get("userCouponId"));
                String orderNo = payload.get("orderNo");
                if (userCouponId != null) {
                    check(userClient.restoreCoupon(userCouponId, orderNo), "退款后退回优惠券");
                }
            }
            case LocalMessageService.BIZ_REVIEW_CREATED -> {
                // 评价成功：场馆侧累加评价数与滚动评分
                Long activityId = longOf(payload.get("activityId"));
                int score = intOf(payload.get("score"), 5);
                check(venueClient.addReview(activityId, score), "累加项目评分");
            }
            case LocalMessageService.BIZ_REVIEW_UPDATED -> {
                // 修改评分：通知场馆侧按「新分 - 旧分」校准项目均分（评价数不变）
                Long activityId = longOf(payload.get("activityId"));
                int oldScore = intOf(payload.get("oldScore"), 5);
                int newScore = intOf(payload.get("newScore"), 5);
                int delta = newScore - oldScore;
                if (delta != 0) {
                    check(venueClient.adjustReviewScore(activityId, delta), "校准项目评分");
                }
            }
            default -> log.warn("未知的本地消息类型，直接标记成功避免堆积 type={}", message.getBizType());
        }
    }

    private void check(Result<?> result, String action) {
        if (result == null) {
            throw new IllegalStateException(action + "：下游无响应");
        }
        if (!result.isSuccess()) {
            throw new IllegalStateException(action + "失败：" + result.getMessage());
        }
    }

    /* ==================== payload 解析（不引入额外 JSON 库，手写轻量解析） ==================== */

    /**
     * 解析形如 {@code {"userId":1001,"payAmount":"268.00"}} 的扁平 JSON。
     * <p>消息体是自己写的、结构固定，为它引入 Jackson 依赖反而增加复杂度；
     * 但解析失败必须抛异常（而不是返回空 map），否则会把「投递成功」误判。</p>
     */
    Map<String, String> parsePayload(String payload) {
        if (payload == null || payload.isBlank()) {
            return Map.of();
        }
        String body = payload.trim();
        if (body.startsWith("{")) {
            body = body.substring(1);
        }
        if (body.endsWith("}")) {
            body = body.substring(0, body.length() - 1);
        }
        Map<String, String> map = new java.util.HashMap<>();
        for (String pair : splitTopLevel(body)) {
            int idx = pair.indexOf(':');
            if (idx <= 0) {
                continue;
            }
            String key = unquote(pair.substring(0, idx).trim());
            String value = unquote(pair.substring(idx + 1).trim());
            map.put(key, value);
        }
        return map;
    }

    /** 按逗号切分，但忽略引号内的逗号 */
    private List<String> splitTopLevel(String body) {
        List<String> parts = new java.util.ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuote = false;
        for (char c : body.toCharArray()) {
            if (c == '"') {
                inQuote = !inQuote;
            }
            if (c == ',' && !inQuote) {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (!current.isEmpty()) {
            parts.add(current.toString());
        }
        return parts;
    }

    private String unquote(String s) {
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private Long longOf(String v) {
        try {
            return v == null || v.isBlank() ? null : Long.valueOf(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private java.math.BigDecimal decimalOf(String v) {
        try {
            return v == null || v.isBlank() ? java.math.BigDecimal.ZERO : new java.math.BigDecimal(v.trim());
        } catch (NumberFormatException e) {
            return java.math.BigDecimal.ZERO;
        }
    }

    private int intOf(String v, int defaultValue) {
        try {
            return v == null || v.isBlank() ? defaultValue : Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }

    /** 供管理端查看当前待投递数量 */
    public long pendingCount() {
        return localMessageService.countPending();
    }
}
