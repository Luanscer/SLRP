package com.slrp.api.client;

import com.slrp.api.client.fallback.UserClientFallbackFactory;
import com.slrp.api.dto.CouponDTO;
import com.slrp.api.dto.UserDTO;
import com.slrp.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;

/**
 * 调用 user-service 的 Feign 客户端。
 * <p>name 必须与 user-service 的 spring.application.name 一致，才能被 LoadBalancer 解析。</p>
 */
@FeignClient(name = "slrp-user", path = "/inner/user", contextId = "userClient",
        fallbackFactory = UserClientFallbackFactory.class)
public interface UserClient {

    /**
     * 按 ID 查询用户。
     */
    @GetMapping("/{id}")
    Result<UserDTO> getById(@PathVariable("id") Long id);

    /**
     * 查询用户券，并校验：属于该用户、未使用、在有效期内、满足门槛、门店限制。
     *
     * @param userCouponId 用户券 ID
     * @param userId       下单用户
     * @param venueId      下单门店（用于门店限制校验）
     * @param amount       订单原始金额（用于门槛校验）
     * @return 校验通过返回券信息（含抵扣所需字段），不通过返回失败码
     */
    @GetMapping("/coupon/check")
    Result<CouponDTO> checkCoupon(@RequestParam("userCouponId") Long userCouponId,
                                  @RequestParam("userId") Long userId,
                                  @RequestParam("venueId") Long venueId,
                                  @RequestParam("amount") BigDecimal amount);

    /**
     * 核销用户券（下单成功后调用）。内部做「未使用 -> 已使用」的条件更新，保证幂等。
     */
    @PostMapping("/coupon/use")
    Result<Boolean> useCoupon(@RequestParam("userCouponId") Long userCouponId,
                              @RequestParam("userId") Long userId,
                              @RequestParam("orderNo") String orderNo);

    /**
     * 退回用户券（订单取消/退款时调用）。
     */
    @PostMapping("/coupon/restore")
    Result<Boolean> restoreCoupon(@RequestParam("userCouponId") Long userCouponId,
                                  @RequestParam("orderNo") String orderNo);

    /**
     * 累计消费金额（用于会员等级成长），订单核销后调用。
     */
    @PostMapping("/consume")
    Result<Boolean> addConsume(@RequestParam("userId") Long userId,
                               @RequestParam("amount") BigDecimal amount);

    /**
     * 绑定商家身份：把用户升级为 MERCHANT 并记住其 merchantId。
     * <p>商家入驻审核通过时由 venue-service 调用。已是该商家的商家则幂等返回成功。</p>
     */
    @PostMapping("/bind-merchant")
    Result<Boolean> bindMerchant(@RequestParam("userId") Long userId,
                                 @RequestParam("merchantId") Long merchantId);

    /**
     * 发送站内消息（其他微服务用户在订单/退款/核销/评价/入驻等状态变化时调用）。
     *
     * @param userId  接收用户
     * @param type    消息类型：SYSTEM 系统通知 / SALE 开售提醒
     * @param title   标题，最长 100 字
     * @param content 正文，最长 500 字
     * @param link    前端路由链接，可为空
     * @param bizId   业务单据 ID，可为空
     */
    @PostMapping("/notification/send")
    Result<Boolean> sendNotification(@RequestParam("userId") Long userId,
                                     @RequestParam("type") String type,
                                     @RequestParam("title") String title,
                                     @RequestParam("content") String content,
                                     @RequestParam(value = "link", required = false) String link,
                                     @RequestParam(value = "bizId", required = false) Long bizId);
}
