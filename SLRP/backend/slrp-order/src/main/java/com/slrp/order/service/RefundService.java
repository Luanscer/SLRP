package com.slrp.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.slrp.api.client.VenueClient;
import com.slrp.api.dto.RefundCalcDTO;
import com.slrp.common.enums.OrderStatus;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import com.slrp.common.util.BizNoUtils;
import com.slrp.order.dto.RefundApplyDTO;
import com.slrp.order.dto.RefundVO;
import com.slrp.order.entity.Order;
import com.slrp.order.entity.Refund;
import com.slrp.order.mapper.OrderMapper;
import com.slrp.order.mapper.PaymentMapper;
import com.slrp.order.mapper.RefundMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 退款流程：用户申请 → 商家/平台审核 → 通过后回滚库存与优惠券。
 *
 * <p><b>关键设计：手续费不在这里算</b>。阶梯退改规则只存在 venue-service 一处，
 * 这里通过 Feign 调 {@code /inner/venue/refund/calculate} 拿到「扣多少、退多少」。
 * 若两边各写一份算法，某天运营改了规则，两个服务算出来的钱就不一样了——
 * 这是分布式系统里最经典的"逻辑复制"故障。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundService {

    private final RefundMapper refundMapper;
    private final OrderMapper orderMapper;
    private final PaymentMapper paymentMapper;
    private final OrderService orderService;
    private final VenueClient venueClient;
    private final LocalMessageService localMessageService;
    private final OrderNotifyHelper notifyHelper;

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    /**
     * 用户申请退款。
     *
     * <p>顺序：先算手续费 → 落退款单 → 订单流转到「退款中」。
     * 订单状态用条件更新，避免同一订单并发提交两笔退款。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public RefundVO apply(Long orderId, Long userId, RefundApplyDTO dto) {
        Order order = orderService.requireOrder(orderId);
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.ORDER_NOT_OWNER);
        }
        if (OrderStatus.of(order.getStatus()) != OrderStatus.PAID) {
            throw new BizException(ResultCode.REFUND_NOT_ALLOWED, "仅「待使用」订单可申请退款");
        }

        LocalDateTime sessionTime = LocalDateTime.of(order.getSessionDate(), order.getStartTime());
        if (sessionTime.isBefore(LocalDateTime.now())) {
            throw new BizException(ResultCode.REFUND_NOT_ALLOWED, "场次已开始，无法退款");
        }

        // 已有退款单未结案，不重复受理
        Long applied = refundMapper.selectCount(new LambdaQueryWrapper<Refund>()
                .eq(Refund::getOrderId, orderId)
                .in(Refund::getStatus, List.of(0, 1)));
        if (applied > 0) {
            throw new BizException(ResultCode.REFUND_AUDIT_REQUIRED, "该订单已有退款申请，请勿重复提交");
        }

        RefundCalcDTO calc = calcRefund(order, sessionTime);

        // 订单状态先流转，失败则整笔回滚（避免出现"有退款单但订单仍待使用"的不一致）
        int affected = orderMapper.markRefunding(orderId);
        if (affected == 0) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR, "订单状态已变更，请刷新后重试");
        }

        Refund refund = new Refund();
        refund.setRefundNo(BizNoUtils.refundNo());
        refund.setOrderId(order.getId());
        refund.setOrderNo(order.getOrderNo());
        refund.setUserId(userId);
        refund.setVenueId(order.getVenueId());
        refund.setRefundAmount(calc.getRefundAmount());
        refund.setFeeAmount(calc.getFeeAmount());
        refund.setReason(dto.getReason());
        refund.setRuleSnapshot(calc.getRuleSnapshot());
        refund.setStatus(0);
        refundMapper.insert(refund);

        log.info("用户申请退款 refundNo={} orderNo={} refundAmount={} fee={} rule={}",
                refund.getRefundNo(), order.getOrderNo(), calc.getRefundAmount(),
                calc.getFeeAmount(), calc.getRuleName());
        return toVO(refund, order);
    }

    /**
     * 审核退款。
     *
     * @param approve true 通过并退款；false 驳回，订单退回「待使用」
     */
    @Transactional(rollbackFor = Exception.class)
    public RefundVO audit(Long refundId, boolean approve, Long auditUserId, String remark) {
        Refund refund = refundMapper.selectById(refundId);
        if (refund == null) {
            throw new BizException(ResultCode.NOT_FOUND, "退款单不存在");
        }
        if (refund.getStatus() != null && refund.getStatus() != 0) {
            throw new BizException(ResultCode.DATA_CONFLICT, "该退款单已审核，请勿重复操作");
        }
        Order order = orderService.requireOrder(refund.getOrderId());
        LocalDateTime now = LocalDateTime.now();

        if (approve) {
            int affected = refundMapper.approve(refundId, auditUserId, remark, now);
            if (affected == 0) {
                throw new BizException(ResultCode.DATA_CONFLICT, "退款单状态已变更");
            }
            int orderAffected = orderMapper.markRefunded(order.getId(), now,
                    "退款通过：" + (remark == null ? "商家审核同意" : remark));
            if (orderAffected == 0) {
                throw new BizException(ResultCode.ORDER_STATUS_ERROR, "订单状态不支持退款通过");
            }
            // 支付流水置为已退款
            paymentMapper.markRefunded(order.getId(), now);
            // 归还场次名额（名额是稀缺资源，必须立刻归还而不是等异步补偿）
            rollbackStockQuietly(order);
            // 优惠券退回走异步消息
            if (order.getCouponId() != null) {
                localMessageService.enqueue(LocalMessageService.BIZ_ORDER_REFUNDED, order.getOrderNo(),
                        "{\"orderNo\":\"" + order.getOrderNo()
                                + "\",\"userCouponId\":\"" + order.getCouponId() + "\"}");
            }
            log.info("退款通过 refundNo={} orderNo={} refundAmount={} fee={}",
                    refund.getRefundNo(), order.getOrderNo(),
                    refund.getRefundAmount(), refund.getFeeAmount());
            // 站内消息：退款到账
            notifyHelper.notifyAfterCommit(order.getUserId(), "退款成功",
                    "订单 " + order.getOrderNo() + " 的退款申请已审核通过，"
                            + "退款金额 ¥" + refund.getRefundAmount()
                            + (refund.getFeeAmount() != null && refund.getFeeAmount().signum() > 0
                            ? "（已扣除手续费 ¥" + refund.getFeeAmount() + "）" : "")
                            + "，将按原支付渠道退回。",
                    "/order/" + order.getId(), order.getId());
        } else {
            int affected = refundMapper.reject(refundId, auditUserId, remark, now);
            if (affected == 0) {
                throw new BizException(ResultCode.DATA_CONFLICT, "退款单状态已变更");
            }
            // 驳回：订单退回待使用，名额与券都不用动
            orderMapper.markRefundRejected(order.getId());
            log.info("退款驳回 refundNo={} orderNo={} remark={}",
                    refund.getRefundNo(), order.getOrderNo(), remark);
            // 站内消息：退款被驳回
            notifyHelper.notifyAfterCommit(order.getUserId(), "退款申请被驳回",
                    "订单 " + order.getOrderNo() + " 的退款申请未通过"
                            + (remark == null || remark.isBlank() ? "。" : "，原因：" + remark + "。")
                            + "订单已恢复为待使用，可按时到店体验。",
                    "/order/" + order.getId(), order.getId());
        }

        Refund latest = refundMapper.selectById(refundId);
        return toVO(latest, orderService.requireOrder(latest.getOrderId()));
    }

    /* ==================== 查询 ==================== */

    public PageResult<RefundVO> pageByUser(Long userId, long pageNum, long pageSize) {
        Page<Refund> page = refundMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Refund>()
                        .eq(Refund::getUserId, userId)
                        .orderByDesc(Refund::getId));
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(),
                page.getRecords().stream()
                        .map(r -> toVO(r, orderMapper.selectById(r.getOrderId())))
                        .toList());
    }

    public PageResult<RefundVO> pageForAudit(Long venueId, Integer status, long pageNum, long pageSize) {
        Page<Refund> page = refundMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Refund>()
                        .eq(venueId != null, Refund::getVenueId, venueId)
                        .eq(status != null, Refund::getStatus, status)
                        .orderByDesc(Refund::getId));
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(),
                page.getRecords().stream()
                        .map(r -> toVO(r, orderMapper.selectById(r.getOrderId())))
                        .toList());
    }

    /**
     * 按门店集合分页（商家后台用）。
     * <p>商家可能有多家门店，只传单个 venueId 会漏单，所以提供集合版本。</p>
     */
    public PageResult<RefundVO> pageForAuditInVenues(List<Long> venueIds, Integer status,
                                                     long pageNum, long pageSize) {
        if (venueIds == null || venueIds.isEmpty()) {
            return PageResult.empty(pageNum, pageSize);
        }
        Page<Refund> page = refundMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Refund>()
                        .in(Refund::getVenueId, venueIds)
                        .eq(status != null, Refund::getStatus, status)
                        .orderByDesc(Refund::getId));
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(),
                page.getRecords().stream()
                        .map(r -> toVO(r, orderMapper.selectById(r.getOrderId())))
                        .toList());
    }

    public RefundVO detail(Long refundId) {
        Refund refund = refundMapper.selectById(refundId);
        if (refund == null) {
            throw new BizException(ResultCode.NOT_FOUND, "退款单不存在");
        }
        return toVO(refund, orderMapper.selectById(refund.getOrderId()));
    }

    /* ==================== 内部工具 ==================== */

    /**
     * 调用场馆服务算退款金额。场馆服务抛出的业务异常会以 Result.code != 0 的形式返回，
     * 这里要把它转成用户能看懂的话，而不是透出一个 500。
     */
    private RefundCalcDTO calcRefund(Order order, LocalDateTime sessionTime) {
        Result<RefundCalcDTO> result;
        try {
            result = venueClient.calculateRefund(order.getActivityId(), order.getVenueId(),
                    order.getPayAmount(), sessionTime.format(TIME_FMT));
        } catch (Exception e) {
            log.error("调用退改规则计算失败 orderNo={}", order.getOrderNo(), e);
            throw new BizException(ResultCode.SYSTEM_ERROR, "退改规则计算失败，请稍后重试");
        }
        if (result == null) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "退改规则服务无响应");
        }
        if (!result.isSuccess()) {
            // 场馆服务判定「不可退」时走到这里，用它的原始提示
            throw new BizException(ResultCode.REFUND_NOT_ALLOWED,
                    result.getMessage() == null ? "当前时间不支持退款" : result.getMessage());
        }
        RefundCalcDTO dto = result.getData();
        if (dto == null) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "退改规则返回为空");
        }
        if (dto.getRefundAmount() == null) {
            dto.setRefundAmount(order.getPayAmount());
        }
        if (dto.getFeeAmount() == null) {
            dto.setFeeAmount(BigDecimal.ZERO);
        }
        return dto;
    }

    private void rollbackStockQuietly(Order order) {
        try {
            venueClient.rollbackStock(com.slrp.api.dto.StockChangeDTO.builder()
                    .sessionId(order.getSessionId())
                    .count(order.getPeopleCount())
                    .orderNo(order.getOrderNo())
                    .rollback(Boolean.TRUE)
                    .price(order.getUnitPrice())
                    .build());
        } catch (Exception e) {
            log.error("退款成功但库存归还失败，需人工对账 orderNo={}", order.getOrderNo(), e);
        }
    }

    public RefundVO toVO(Refund refund, Order order) {
        if (refund == null) {
            return null;
        }
        RefundVO vo = new RefundVO();
        vo.setId(refund.getId());
        vo.setRefundNo(refund.getRefundNo());
        vo.setOrderId(refund.getOrderId());
        vo.setOrderNo(refund.getOrderNo());
        vo.setUserId(refund.getUserId());
        vo.setVenueId(refund.getVenueId());
        vo.setRefundAmount(refund.getRefundAmount());
        vo.setFeeAmount(refund.getFeeAmount());
        vo.setReason(refund.getReason());
        vo.setStatus(refund.getStatus());
        vo.setStatusText(refundStatusText(refund.getStatus()));
        vo.setAuditUserId(refund.getAuditUserId());
        vo.setAuditTime(refund.getAuditTime());
        vo.setAuditRemark(refund.getAuditRemark());
        vo.setRefundTime(refund.getRefundTime());
        vo.setCreateTime(refund.getCreateTime());
        if (order != null) {
            vo.setUserId(order.getUserId());
            vo.setVenueName(order.getVenueName());
            vo.setActivityTitle(order.getActivityTitle());
            vo.setPayAmount(order.getPayAmount());
        }
        return vo;
    }

    private String refundStatusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case 0 -> "待审核";
            case 1 -> "已通过";
            case 2 -> "已驳回";
            default -> "未知";
        };
    }
}
