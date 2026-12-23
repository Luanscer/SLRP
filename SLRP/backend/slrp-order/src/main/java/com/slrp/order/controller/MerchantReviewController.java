package com.slrp.order.controller;

import com.slrp.api.client.VenueClient;
import com.slrp.common.annotation.RequireRole;
import com.slrp.common.constant.CommonConstants;
import com.slrp.common.context.LoginUser;
import com.slrp.common.context.UserContext;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.PageQuery;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import com.slrp.order.dto.ReviewVO;
import com.slrp.order.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 商家端评价管理：查看本店评价、回复评价、待回复统计。
 *
 * <p><b>为什么不放在 C 端的 {@link ReviewController} 里</b>：C 端接口不登录也能看评价列表，
 * 而这里的每个接口都涉及「哪家店的评价」这个归属判断，一旦混在同一个 Controller 里，
 * 很容易出现「某个方法忘了加角色注解」的漏洞。分开写，类上一条
 * {@code @RequireRole} 就把整组接口护住了。</p>
 *
 * <p><b>门店范围一律服务端算</b>：和订单管理同样的做法——普通商家传什么 venueIds
 * 都不采信，只认 {@code venueClient.listVenueIdsByMerchant(merchantId)} 查出来的门店；
 * 管理员必须显式传 venueIds，不传就是空（平台回复评价请走 /admin/order/review/**）。
 * 这样即使前端被改、被抓包改参数，也拿不到别家的数据。</p>
 */
@Slf4j
@Tag(name = "商家-评价", description = "本店评价列表、回复评价、待回复统计")
@RestController
@RequestMapping("/merchant/review")
@RequiredArgsConstructor
@RequireRole({CommonConstants.ROLE_MERCHANT, CommonConstants.ROLE_ADMIN})
public class MerchantReviewController {

    private final ReviewService reviewService;
    private final VenueClient venueClient;

    @Operation(summary = "本店评价分页",
            description = "replied=true 只看已回复，false 只看待回复，不传看全部")
    @GetMapping("/page")
    public Result<PageResult<ReviewVO>> page(
            @RequestParam(value = "activityId", required = false) Long activityId,
            @RequestParam(value = "replied", required = false) Boolean replied,
            @RequestParam(value = "venueIds", required = false) List<Long> venueIds,
            @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") long pageSize) {
        List<Long> allowed = resolveScope(venueIds);
        return Result.success(reviewService.pageByVenuesAndReply(
                allowed, activityId, replied, PageQuery.safePageNum(pageNum), PageQuery.safePageSize(pageSize)));
    }

    @Operation(summary = "待回复数量", description = "用于商家工作台角标，只统计未回复的评价")
    @GetMapping("/pending-count")
    public Result<Long> pendingCount(@RequestParam(value = "venueIds", required = false) List<Long> venueIds) {
        return Result.success(reviewService.countPendingReply(resolveScope(venueIds)));
    }

    @Operation(summary = "回复评价", description = "同一评价可覆盖回复内容，以最后一次为准")
    @PostMapping("/{reviewId}/reply")
    public Result<ReviewVO> reply(@PathVariable("reviewId") Long reviewId,
                                  @RequestParam("reply") String reply,
                                  @RequestParam(value = "venueIds", required = false) List<Long> venueIds) {
        List<Long> allowed = resolveScope(venueIds);
        LoginUser user = UserContext.require();
        // 管理员传了空 venueIds 说明没指定门店，此时不允许越界回复——让他走平台接口
        if (allowed.isEmpty() && !user.isAdmin()) {
            throw new BizException(ResultCode.FORBIDDEN, "当前账号未绑定门店，无法回复评价");
        }
        return Result.success(reviewService.reply(
                reviewId, user.isAdmin() && allowed.isEmpty() ? null : allowed, reply));
    }

    /**
     * 计算本次请求可操作的门店范围。
     * <p>与 {@code MerchantOrderController#resolveScope} 保持完全一致的语义，
     * 两处不能有分歧，否则会出现「订单看得到但评价看不到」的错位。</p>
     */
    private List<Long> resolveScope(List<Long> explicit) {
        LoginUser user = UserContext.require();
        if (user.isAdmin()) {
            return explicit == null ? List.of() : explicit;
        }
        if (user.getMerchantId() == null) {
            return List.of();
        }
        try {
            Result<List<Long>> result = venueClient.listVenueIdsByMerchant(user.getMerchantId());
            if (result != null && result.isSuccess() && result.getData() != null) {
                return result.getData();
            }
            log.warn("查询商家门店列表返回异常 merchantId={} result={}", user.getMerchantId(), result);
        } catch (Exception e) {
            log.error("查询商家门店列表失败 merchantId={}", user.getMerchantId(), e);
        }
        return List.of();
    }
}
