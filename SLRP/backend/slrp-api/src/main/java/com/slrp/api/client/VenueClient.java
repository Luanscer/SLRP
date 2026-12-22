package com.slrp.api.client;

import com.slrp.api.client.fallback.VenueClientFallbackFactory;
import com.slrp.api.dto.RefundCalcDTO;
import com.slrp.api.dto.ReminderActivityDTO;
import com.slrp.api.dto.SessionDTO;
import com.slrp.api.dto.StockChangeDTO;
import com.slrp.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * 调用 venue-service 的 Feign 客户端。
 */
@FeignClient(name = "slrp-venue", path = "/inner/venue", contextId = "venueClient",
        fallbackFactory = VenueClientFallbackFactory.class)
public interface VenueClient {

    /**
     * 查询场次详情（含项目标题、门店名、时长等冗余字段），下单前校验用。
     */
    @GetMapping("/session/{id}")
    Result<SessionDTO> getSession(@PathVariable("id") Long id);

    /**
     * 批量查询场次。
     */
    @PostMapping("/session/batch")
    Result<List<SessionDTO>> listSessions(@RequestBody List<Long> sessionIds);

    /**
     * 扣减场次库存（原子操作）。
     * <p>venue-service 内部执行
     * {@code UPDATE t_session SET remaining_seats = remaining_seats - #{count}
     * WHERE id = #{sessionId} AND remaining_seats >= #{count}}，
     * 返回受影响行数 > 0 才算成功，从根本上杜绝超卖。</p>
     *
     * @return 成功返回 true；库存不足返回 false（不抛异常，便于下单流程回滚判断）
     */
    @PostMapping("/session/deduct")
    Result<Boolean> deductStock(@RequestBody StockChangeDTO request);

    /**
     * 归还场次库存（订单取消/超时/退款时调用）。幂等由 order-service 的状态机保证。
     */
    @PostMapping("/session/rollback")
    Result<Boolean> rollbackStock(@RequestBody StockChangeDTO request);

    /**
     * 核销后通知 venue-service 更新统计（可选，失败不影响核销主流程）。
     */
    @PostMapping("/session/verify-stat")
    Result<Boolean> increaseVerifyStat(@RequestParam("sessionId") Long sessionId,
                                       @RequestParam("count") Integer count);

    /**
     * 计算退款金额（用户申请退款时调用）。
     * <p>退改规则只存在 venue-service 一处，order-service 不复制一份算法，
     * 否则规则调整后两个服务的口径必然漂移。</p>
     *
     * @return 扣除手续费后的实退金额与被命中的规则快照
     */
    @GetMapping("/refund/calculate")
    Result<RefundCalcDTO> calculateRefund(@RequestParam("activityId") Long activityId,
                                          @RequestParam("venueId") Long venueId,
                                          @RequestParam("payAmount") BigDecimal payAmount,
                                          @RequestParam("sessionTime") String sessionTime);

    /**
     * 累加项目销量与门店成交单数（订单支付成功后调用）。
     */
    @PostMapping("/stat/order-paid")
    Result<Boolean> increaseOrderPaid(@RequestParam("activityId") Long activityId,
                                      @RequestParam("venueId") Long venueId,
                                      @RequestParam("count") Integer count);

    /**
     * 获取退改说明文案（展示在下单确认页）。
     * <p>文案由场馆服务的规则引擎生成，交易服务只透传，避免两边各写一套话术。</p>
     */
    @GetMapping("/refund/describe")
    Result<String> refundRuleText(@RequestParam("activityId") Long activityId,
                                  @RequestParam("venueId") Long venueId);

    /**
     * 评价后累加项目评分与评价数（滚动平均，由场馆服务在自己的库里算）。
     * <p>评分只存在场馆服务一处，order-service 不复制一份平均分算法，
     * 否则两边的取整口径必然漂移。</p>
     */
    @PostMapping("/stat/review")
    Result<Boolean> addReview(@RequestParam("activityId") Long activityId,
                              @RequestParam("score") Integer score);

    /**
     * 评价评分被修改后，按「新分 - 旧分」的差值校准项目均分（评价数不变）。
     *
     * @param delta 评分差值，可正可负
     */
    @PostMapping("/stat/review/adjust")
    Result<Boolean> adjustReviewScore(@RequestParam("activityId") Long activityId,
                                      @RequestParam("delta") Integer delta);

    /**
     * 查询某商家名下的门店 ID 列表。
     * <p>order-service 没有门店表，商家看订单时必须先知道"我有哪些门店"，
     * 只能问场馆服务要。返回 ID 列表而不是完整门店对象，减少跨服务传输量。</p>
     */
    @GetMapping("/venue/ids-by-merchant")
    Result<List<Long>> listVenueIdsByMerchant(@RequestParam("merchantId") Long merchantId);

    /**
     * 查询项目的开售提醒摘要（标题、封面、门店名、项目与门店状态）。
     * <p>用户服务只有用户库，提醒订阅与发送时需要展示项目信息且判断是否仍可售。</p>
     */
    @GetMapping("/activity/{id}/reminder-info")
    Result<ReminderActivityDTO> getReminderInfo(@PathVariable("id") Long activityId);

    /**
     * 批量查询门店名称（id -> venueName），用户服务展示优惠券限定门店时使用。
     */
    @PostMapping("/venue/names")
    Result<java.util.Map<Long, String>> venueNames(@RequestBody List<Long> ids);
}
