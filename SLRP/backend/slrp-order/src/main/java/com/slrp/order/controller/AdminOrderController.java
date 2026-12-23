package com.slrp.order.controller;

import com.slrp.common.annotation.RequireRole;
import com.slrp.common.constant.CommonConstants;
import com.slrp.common.context.UserContext;
import com.slrp.common.result.PageQuery;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.order.dto.OrderQuery;
import com.slrp.order.dto.OrderVO;
import com.slrp.order.dto.RefundVO;
import com.slrp.order.dto.ReviewVO;
import com.slrp.order.service.OrderService;
import com.slrp.order.service.RefundService;
import com.slrp.order.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 平台管理员：全平台订单、退款仲裁、评价审核、数据总览。
 */
@Tag(name = "管理员-订单", description = "全平台订单、退款仲裁、评价审核、数据总览")
@RestController
@RequestMapping("/admin/order")
@RequiredArgsConstructor
@RequireRole(CommonConstants.ROLE_ADMIN)
public class AdminOrderController {

    private final OrderService orderService;
    private final RefundService refundService;
    private final ReviewService reviewService;

    @Operation(summary = "全平台订单分页")
    @GetMapping("/page")
    public Result<PageResult<OrderVO>> page(OrderQuery query) {
        return Result.success(orderService.pageAll(query, query.getVenueId()));
    }

    @Operation(summary = "全平台订单详情")
    @GetMapping("/{orderId}")
    public Result<OrderVO> detail(@PathVariable("orderId") Long orderId) {
        return Result.success(orderService.detail(orderId, null, true));
    }

    @Operation(summary = "退款单分页（仲裁用）")
    @GetMapping("/refund/page")
    public Result<PageResult<RefundVO>> refundPage(
            @RequestParam(value = "venueId", required = false) Long venueId,
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") long pageSize) {
        return Result.success(refundService.pageForAudit(venueId, status,
                PageQuery.safePageNum(pageNum), PageQuery.safePageSize(pageSize)));
    }

    @Operation(summary = "退款仲裁", description = "平台介入：通过或驳回商家未处理的退款申请")
    @PostMapping("/refund/{refundId}/audit")
    public Result<RefundVO> audit(@PathVariable("refundId") Long refundId,
                                  @RequestParam("approve") boolean approve,
                                  @RequestParam(value = "remark", required = false) String remark) {
        return Result.success(refundService.audit(refundId, approve,
                UserContext.requireUserId(), remark));
    }

    @Operation(summary = "评价分页（含已隐藏）")
    @GetMapping("/review/page")
    public Result<PageResult<ReviewVO>> reviewPage(
            @RequestParam(value = "venueId", required = false) Long venueId,
            @RequestParam(value = "activityId", required = false) Long activityId,
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") long pageSize) {
        return Result.success(reviewService.pageAll(venueId, activityId, status,
                PageQuery.safePageNum(pageNum), PageQuery.safePageSize(pageSize)));
    }

    @Operation(summary = "隐藏/恢复评价", description = "status=1 正常展示，0 隐藏")
    @PutMapping("/review/{reviewId}/status")
    public Result<Void> changeReviewStatus(@PathVariable("reviewId") Long reviewId,
                                           @RequestParam("status") Integer status) {
        reviewService.changeStatus(reviewId, status);
        return Result.success();
    }

    @Operation(summary = "平台回复评价", description = "商家未回复时平台代答，或对统一口径的说明做补充")
    @PostMapping("/review/{reviewId}/reply")
    public Result<ReviewVO> replyReview(@PathVariable("reviewId") Long reviewId,
                                        @RequestParam("reply") String reply) {
        // 管理员不限门店：传 null 表示不做归属校验
        return Result.success(reviewService.reply(reviewId, (java.util.Collection<Long>) null, reply));
    }

    @Operation(summary = "平台数据总览")
    @GetMapping("/overview")
    public Result<java.util.Map<String, Object>> overview(
            @RequestParam(value = "days", defaultValue = "30") int days) {
        LocalDateTime to = LocalDateTime.now();
        LocalDateTime from = LocalDate.now().minusDays(days).atStartOfDay();
        return Result.success(orderService.overview(from, to));
    }
}
