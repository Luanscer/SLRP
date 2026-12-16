package com.slrp.api.client.fallback;

import com.slrp.api.client.OrderClient;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/**
 * {@link OrderClient} 的熔断降级实现。
 *
 * <p>订单服务不可用时返回统一的失败结果，调用方按 {@code !isSuccess()} 分支处理：
 * 关闭场次/下架项目校验返回失败会阻止本次操作（宁可暂时不能关，也不放过有效订单）；
 * 注销前查询失败则不拦截注销流程（版本号自增与本地匿名化已完成，订单侧匿名化
 * 交由本地消息重试更稳妥，此处保持简单返回失败由调用方决定）。</p>
 */
@Component
public class OrderClientFallbackFactory implements FallbackFactory<OrderClient> {

    private static final String UNAVAILABLE = "订单服务暂不可用，请稍后重试";

    @Override
    public OrderClient create(Throwable cause) {
        return new OrderClient() {
            @Override
            public Result<Long> countActiveBySession(Long sessionId) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<Long> countActiveByActivity(Long activityId) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<Long> countActiveByUser(Long userId) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<Integer> anonymizeUser(Long userId) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }
        };
    }
}
