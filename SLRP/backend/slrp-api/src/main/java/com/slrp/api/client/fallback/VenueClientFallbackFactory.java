package com.slrp.api.client.fallback;

import com.slrp.api.client.VenueClient;
import com.slrp.api.dto.RefundCalcDTO;
import com.slrp.api.dto.ReminderActivityDTO;
import com.slrp.api.dto.SessionDTO;
import com.slrp.api.dto.StockChangeDTO;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * {@link VenueClient} 的熔断降级实现。
 *
 * <p>场馆服务不可用（超时、熔断打开）时 Feign 会调用这里，返回统一的失败
 * {@link Result}，避免把底层连接异常直接抛给调用方。注意返回失败 Result 而不是
 * 抛异常，调用方原有的 {@code !isSuccess()} 判断就能自然走到降级分支：
 * 下单时扣减库存失败会回滚订单、查询类接口返回空列表、本地消息会触发重试。</p>
 */
@Component
public class VenueClientFallbackFactory implements FallbackFactory<VenueClient> {

    private static final String UNAVAILABLE = "场馆服务暂不可用，请稍后重试";

    @Override
    public VenueClient create(Throwable cause) {
        return new VenueClient() {
            @Override
            public Result<SessionDTO> getSession(Long id) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<List<SessionDTO>> listSessions(List<Long> sessionIds) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<Boolean> deductStock(StockChangeDTO request) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<Boolean> rollbackStock(StockChangeDTO request) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<Boolean> increaseVerifyStat(Long sessionId, Integer count) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<RefundCalcDTO> calculateRefund(Long activityId, Long venueId,
                                                         BigDecimal payAmount, String sessionTime) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<Boolean> increaseOrderPaid(Long activityId, Long venueId, Integer count) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<String> refundRuleText(Long activityId, Long venueId) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<Boolean> addReview(Long activityId, Integer score) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<Boolean> adjustReviewScore(Long activityId, Integer delta) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<List<Long>> listVenueIdsByMerchant(Long merchantId) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<ReminderActivityDTO> getReminderInfo(Long activityId) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<java.util.Map<Long, String>> venueNames(List<Long> ids) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }
        };
    }
}
