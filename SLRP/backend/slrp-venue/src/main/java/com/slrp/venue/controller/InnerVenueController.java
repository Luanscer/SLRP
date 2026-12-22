package com.slrp.venue.controller;

import com.slrp.api.dto.RefundCalcDTO;
import com.slrp.api.dto.SessionDTO;
import com.slrp.api.dto.StockChangeDTO;
import com.slrp.common.result.Result;
import com.slrp.venue.service.ActivityService;
import com.slrp.venue.service.RefundRuleService;
import com.slrp.venue.service.SessionService;
import com.slrp.venue.service.VenueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 内部接口：仅供其他微服务通过 Feign 调用，网关不对外暴露 /inner/**。
 * <p>路径与 slrp-api 中的 {@link com.slrp.api.client.VenueClient} 严格对应，
 * 改动任一侧必须同步另一侧。</p>
 */
@Tag(name = "内部接口-场馆", description = "服务间调用，不对外暴露")
@RestController
@RequestMapping("/inner/venue")
@RequiredArgsConstructor
public class InnerVenueController {

    private final SessionService sessionService;
    private final VenueService venueService;
    private final ActivityService activityService;
    private final RefundRuleService refundRuleService;

    @Operation(summary = "查询场次（下单前校验）")
    @GetMapping("/session/{id}")
    public Result<SessionDTO> getSession(@PathVariable("id") Long id) {
        return Result.success(sessionService.getSessionForOrder(id));
    }

    @Operation(summary = "批量查询场次")
    @PostMapping("/session/batch")
    public Result<List<SessionDTO>> listSessions(@RequestBody List<Long> sessionIds) {
        return Result.success(sessionService.listSessions(sessionIds));
    }

    @Operation(summary = "扣减场次库存", description = "条件更新，返回 false 表示名额不足")
    @PostMapping("/session/deduct")
    public Result<Boolean> deductStock(@RequestBody StockChangeDTO request) {
        return Result.success(sessionService.deductStock(request));
    }

    @Operation(summary = "归还场次库存")
    @PostMapping("/session/rollback")
    public Result<Boolean> rollbackStock(@RequestBody StockChangeDTO request) {
        return Result.success(sessionService.rollbackStock(request));
    }

    @Operation(summary = "核销后累加统计")
    @PostMapping("/session/verify-stat")
    public Result<Boolean> increaseVerifyStat(@RequestParam("sessionId") Long sessionId,
                                              @RequestParam("count") Integer count) {
        return Result.success(sessionService.increaseVerifyStat(sessionId, count));
    }

    @Operation(summary = "累加门店成交单数")
    @PostMapping("/venue/order-count")
    public Result<Boolean> increaseOrderCount(@RequestParam("venueId") Long venueId) {
        venueService.increaseOrderCount(venueId);
        return Result.success(Boolean.TRUE);
    }

    @Operation(summary = "计算退款金额", description = "规则引擎只在场馆服务一处，交易服务远程调用避免口径漂移")
    @GetMapping("/refund/calculate")
    public Result<RefundCalcDTO> calculateRefund(@RequestParam("activityId") Long activityId,
                                                 @RequestParam("venueId") Long venueId,
                                                 @RequestParam("payAmount") BigDecimal payAmount,
                                                 @RequestParam("sessionTime") String sessionTime) {
        LocalDateTime time = LocalDateTime.parse(sessionTime);
        RefundRuleService.RefundCalc calc =
                refundRuleService.calculate(activityId, venueId, payAmount, time, LocalDateTime.now());
        return Result.success(RefundCalcDTO.builder()
                .feeAmount(calc.feeAmount())
                .refundAmount(calc.refundAmount())
                .feeRate(calc.feeRate())
                .ruleId(calc.ruleId())
                .ruleName(calc.ruleName())
                .hoursBefore(calc.hoursBefore())
                .ruleSnapshot(calc.ruleName() + "（提前 " + calc.hoursBefore() + " 小时，扣费 "
                        + calc.feeRate().multiply(new BigDecimal("100")).stripTrailingZeros().toPlainString() + "%）")
                .build());
    }

    @Operation(summary = "订单支付成功统计", description = "累加项目销量与门店成交单数")
    @PostMapping("/stat/order-paid")
    public Result<Boolean> increaseOrderPaid(@RequestParam("activityId") Long activityId,
                                             @RequestParam("venueId") Long venueId,
                                             @RequestParam("count") Integer count) {
        activityService.increaseSold(activityId, count);
        venueService.increaseOrderCount(venueId);
        return Result.success(Boolean.TRUE);
    }

    @Operation(summary = "评价后累计评分", description = "滚动平均更新项目评分与评价数")
    @PostMapping("/stat/review")
    public Result<Boolean> addReview(@RequestParam("activityId") Long activityId,
                                     @RequestParam("score") Integer score) {
        activityService.addReview(activityId, score);
        return Result.success(Boolean.TRUE);
    }

    @Operation(summary = "评价评分修改后校准", description = "按新旧评分差值校准项目均分，评价数不变")
    @PostMapping("/stat/review/adjust")
    public Result<Boolean> adjustReviewScore(@RequestParam("activityId") Long activityId,
                                             @RequestParam("delta") Integer delta) {
        activityService.adjustReviewScore(activityId, delta);
        return Result.success(Boolean.TRUE);
    }

    @Operation(summary = "获取退改说明文案")
    @GetMapping("/refund/describe")
    public Result<String> refundRuleText(@RequestParam("activityId") Long activityId,
                                         @RequestParam("venueId") Long venueId) {
        return Result.success(refundRuleService.describe(activityId, venueId));
    }

    @Operation(summary = "查询商家名下门店 ID", description = "交易服务按商家筛订单时需要")
    @GetMapping("/venue/ids-by-merchant")
    public Result<List<Long>> listVenueIdsByMerchant(@RequestParam("merchantId") Long merchantId) {
        return Result.success(venueService.listVenueIdsByMerchant(merchantId));
    }

    @Operation(summary = "查询项目开售提醒摘要", description = "用户服务订阅/发送开售提醒时使用")
    @GetMapping("/activity/{id}/reminder-info")
    public Result<com.slrp.api.dto.ReminderActivityDTO> reminderInfo(@PathVariable("id") Long activityId) {
        return Result.success(activityService.reminderInfo(activityId));
    }

    @Operation(summary = "批量查询门店名称", description = "用户服务展示优惠券限定门店时使用，返回 id -> venueName")
    @PostMapping("/venue/names")
    public Result<java.util.Map<Long, String>> venueNames(@RequestBody List<Long> ids) {
        return Result.success(venueService.namesByIds(ids));
    }
}
