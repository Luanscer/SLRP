package com.slrp.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.slrp.common.enums.OrderStatus;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.ResultCode;
import com.slrp.order.dto.OrderVO;
import com.slrp.order.entity.Order;
import com.slrp.order.entity.VerifyRecord;
import com.slrp.order.mapper.OrderMapper;
import com.slrp.order.mapper.VerifyRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 到场核销。
 *
 * <p><b>核销为什么不能只靠"查订单状态再改"</b>：商家在高峰期可能连点两下核销按钮，
 * 或者两个店员同时扫码。若先 select 判断 status=1 再 update，两次请求都能通过判断，
 * 结果是同一个订单被核销两次、核销记录重复、会员成长值双倍累加。
 * 这里用 {@code UPDATE ... WHERE status = 1} 的条件更新，影响 0 行即视为重复核销。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VerifyService {

    private final OrderMapper orderMapper;
    private final VerifyRecordMapper verifyRecordMapper;
    private final OrderService orderService;
    private final LocalMessageService localMessageService;
    private final OrderNotifyHelper notifyHelper;

    /**
     * 凭核销码核销。
     *
     * @param verifyCode 用户出示的 8 位核销码
     * @param operatorId 操作人（商家用户 ID）
     * @param venueId    操作人所属门店，用于越权校验
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderVO verifyByCode(String verifyCode, Long operatorId, Long venueId) {
        Order order = orderService.requireByVerifyCode(verifyCode);
        return doVerify(order, operatorId, venueId);
    }

    /**
     * 凭订单号核销（商家后台订单列表里的"核销"按钮）。
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderVO verifyByOrderNo(String orderNo, Long operatorId, Long venueId) {
        Order order = orderService.requireByOrderNo(orderNo);
        return doVerify(order, operatorId, venueId);
    }

    private OrderVO doVerify(Order order, Long operatorId, Long venueId) {
        // 门店归属校验：商家只能核销自己门店的订单
        if (venueId != null && !venueId.equals(order.getVenueId())) {
            throw new BizException(ResultCode.FORBIDDEN, "该订单不属于当前门店，无法核销");
        }
        if (OrderStatus.of(order.getStatus()) == OrderStatus.FINISHED
                || OrderStatus.of(order.getStatus()) == OrderStatus.REVIEWED) {
            throw new BizException(ResultCode.ORDER_ALREADY_VERIFIED);
        }
        if (OrderStatus.of(order.getStatus()) != OrderStatus.PAID) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR,
                    "订单当前状态为「" + OrderStatusHelper.text(order.getStatus()) + "」，无法核销");
        }

        LocalDateTime now = LocalDateTime.now();
        int affected = orderMapper.markVerified(order.getId(), operatorId, now);
        if (affected == 0) {
            // 并发下另一个线程已经核销成功
            throw new BizException(ResultCode.ORDER_ALREADY_VERIFIED, "该订单已被核销，请勿重复操作");
        }

        VerifyRecord record = new VerifyRecord();
        record.setOrderId(order.getId());
        record.setOrderNo(order.getOrderNo());
        record.setVerifyCode(order.getVerifyCode());
        record.setSessionId(order.getSessionId());
        record.setVenueId(order.getVenueId());
        record.setOperatorId(operatorId);
        record.setPeopleCount(order.getPeopleCount());
        record.setVerifyTime(now);
        verifyRecordMapper.insert(record);

        // 场馆侧核销统计走异步消息（失败不影响"核销成功"这个既成事实）
        localMessageService.enqueue(LocalMessageService.BIZ_ORDER_VERIFIED, order.getOrderNo(),
                "{\"orderNo\":\"" + order.getOrderNo() + "\""
                        + ",\"sessionId\":" + order.getSessionId()
                        + ",\"peopleCount\":" + order.getPeopleCount() + "}");

        // 站内消息：核销成功
        notifyHelper.notifyAfterCommit(order.getUserId(), "订单核销成功",
                "订单 " + order.getOrderNo() + " 已核销，项目「" + order.getActivityTitle()
                        + "」，人数 " + order.getPeopleCount() + " 人，核销时间 " + now.toLocalDate()
                        + "。欢迎评价本次体验。",
                "/order/" + order.getId(), order.getId());

        log.info("核销成功 orderNo={} venueId={} operatorId={} people={}",
                order.getOrderNo(), order.getVenueId(), operatorId, order.getPeopleCount());
        return orderService.toVO(orderService.requireOrder(order.getId()));
    }

    /**
     * 核销记录分页（商家对账用）。
     */
    public PageResult<VerifyRecord> pageRecords(Long venueId, long pageNum, long pageSize) {
        Page<VerifyRecord> page = verifyRecordMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<VerifyRecord>()
                        .eq(venueId != null, VerifyRecord::getVenueId, venueId)
                        .orderByDesc(VerifyRecord::getId));
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(), page.getRecords());
    }

    /**
     * 商家待核销订单（今日到店核销的工作台）。
     */
    public List<Order> listPendingVerify(Long venueId) {
        return orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .eq(venueId != null, Order::getVenueId, venueId)
                .eq(Order::getStatus, OrderStatus.PAID.getCode())
                .orderByAsc(Order::getSessionDate)
                .orderByAsc(Order::getStartTime));
    }
}
