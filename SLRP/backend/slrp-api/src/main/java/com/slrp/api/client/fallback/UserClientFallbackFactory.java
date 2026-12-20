package com.slrp.api.client.fallback;

import com.slrp.api.client.UserClient;
import com.slrp.api.dto.CouponDTO;
import com.slrp.api.dto.UserDTO;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * {@link UserClient} 的熔断降级实现。
 *
 * <p>用户服务不可用时返回统一的失败 {@link Result}，调用方按原有
 * {@code !isSuccess()} 分支处理：下单时优惠券核销失败会整单回滚（不白拿优惠），
 * 查询用户信息失败跳过会员折扣，本地消息触发重试。</p>
 */
@Component
public class UserClientFallbackFactory implements FallbackFactory<UserClient> {

    private static final String UNAVAILABLE = "用户服务暂不可用，请稍后重试";

    @Override
    public UserClient create(Throwable cause) {
        return new UserClient() {
            @Override
            public Result<UserDTO> getById(Long id) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<CouponDTO> checkCoupon(Long userCouponId, Long userId,
                                                 Long venueId, BigDecimal amount) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<Boolean> useCoupon(Long userCouponId, Long userId, String orderNo) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<Boolean> restoreCoupon(Long userCouponId, String orderNo) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<Boolean> addConsume(Long userId, BigDecimal amount) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<Boolean> bindMerchant(Long userId, Long merchantId) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }

            @Override
            public Result<Boolean> sendNotification(Long userId, String type, String title,
                                                    String content, String link, Long bizId) {
                return Result.fail(ResultCode.SYSTEM_ERROR, UNAVAILABLE);
            }
        };
    }
}
