package com.slrp.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.slrp.order.entity.LocalMessage;
import com.slrp.order.mapper.LocalMessageMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 本地消息写入器（事务内调用）。
 *
 * <p>下单、支付、核销、退款这些主流程都只做「必须立刻成功」的事（写订单、扣库存），
 * 而那些「晚一点做也不影响用户」的副作用（加会员成长值、累加销量、发通知）
 * 统一落一条 t_local_message，由 {@link LocalMessageDispatcher} 异步投递。</p>
 *
 * <p>这样做的好处：下游短暂不可用时下单依然能成功，不会因为「加成长值失败」就整单回滚，
 * 用户看到的是「预约成功」，后台数据最终会一致。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LocalMessageService {

    private final LocalMessageMapper localMessageMapper;

    public static final String BIZ_ORDER_PAID = "ORDER_PAID";
    public static final String BIZ_ORDER_CANCELLED = "ORDER_CANCELLED";
    public static final String BIZ_ORDER_VERIFIED = "ORDER_VERIFIED";
    public static final String BIZ_ORDER_REFUNDED = "ORDER_REFUNDED";
    public static final String BIZ_MEMBER_CONSUME = "MEMBER_CONSUME";
    /** 评价创建成功：通知场馆服务累加评价数与滚动评分 */
    public static final String BIZ_REVIEW_CREATED = "REVIEW_CREATED";
    /** 评价评分被修改：通知场馆服务按差值校准项目均分 */
    public static final String BIZ_REVIEW_UPDATED = "REVIEW_UPDATED";

    /**
     * 在当前事务内写入一条待投递消息。
     *
     * @param bizType 业务类型
     * @param bizId   业务主键（订单号），用于幂等与排障
     * @param payload JSON 消息体
     */
    public void enqueue(String bizType, String bizId, String payload) {
        LocalMessage message = new LocalMessage();
        message.setBizType(bizType);
        message.setBizId(bizId);
        message.setPayload(payload);
        message.setStatus(0);
        message.setRetryCount(0);
        message.setNextRetry(LocalDateTime.now());
        localMessageMapper.insert(message);
        log.debug("写入本地消息 id={} type={} bizId={}", message.getId(), bizType, bizId);
    }

    /**
     * 按业务类型与业务主键查最近一条（测试与排障用，也便于冒烟脚本验证消息确实落了库）。
     */
    public LocalMessage findLatest(String bizType, String bizId) {
        return localMessageMapper.selectOne(new LambdaQueryWrapper<LocalMessage>()
                .eq(LocalMessage::getBizType, bizType)
                .eq(LocalMessage::getBizId, bizId)
                .orderByDesc(LocalMessage::getId)
                .last("LIMIT 1"));
    }

    /**
     * 统计待投递 / 已失败消息数（管理端监控用）。
     */
    public long countPending() {
        return localMessageMapper.selectCount(new LambdaQueryWrapper<LocalMessage>()
                .eq(LocalMessage::getStatus, 0));
    }
}
