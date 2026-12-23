package com.slrp.order.controller;

import com.slrp.api.client.VenueClient;
import com.slrp.api.dto.RefundCalcDTO;
import com.slrp.common.annotation.RequireRole;
import com.slrp.common.constant.CommonConstants;
import com.slrp.common.context.LoginUser;
import com.slrp.common.context.UserContext;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.PageQuery;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import com.slrp.order.dto.OrderQuery;
import com.slrp.order.dto.OrderVO;
import com.slrp.order.dto.RefundVO;
import com.slrp.order.service.OrderService;
import com.slrp.order.service.RefundService;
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
 * 商家后台订单与退款审核。
 *
 * <p><b>数据隔离的做法</b>：order-service 自身没有门店表，所以先通过
 * {@link VenueClient#listVenueIdsByMerchant} 拿到「我的门店 ID 集合」，
 * 再用 {@code venue_id IN (...)} 把订单查询限制在自己的门店范围内。
 * 这一步不能省：只靠前端传 venueId 过滤等于没有隔离，商家改个参数就能看别人的订单。</p>
 */
@Slf4j
@Tag(name = "商家-订单", description = "商家查看本店订单、退款审核、经营数据")
@RestController
@RequestMapping("/merchant/order")
@RequiredArgsConstructor
@RequireRole({CommonConstants.ROLE_MERCHANT, CommonConstants.ROLE_ADMIN})
public class MerchantOrderController {

    private final OrderService orderService;
    private final RefundService refundService;
    private final VenueClient venueClient;

    @Operation(summary = "本店订单分页")
    @GetMapping("/page")
    public Result<PageResult<OrderVO>> page(OrderQuery query,
                                            @RequestParam(value = "venueIds", required = false) List<Long> venueIds) {
        List<Long> allowed = resolveScope(venueIds);
        if (allowed.isEmpty()) {
            // 名下没有门店（比如刚注册还没建店），直接返回空页而不是把自己门店过滤成 all
            return Result.success(PageResult.empty(query.resolvePageNum(), query.resolvePageSize()));
        }
        if (allowed.size() == 1) {
            return Result.success(orderService.pageAll(query, allowed.get(0)));
        }
        return Result.success(orderService.pageAllInVenues(query, allowed));
    }

    @Operation(summary = "订单详情（限本店）")
    @GetMapping("/{orderId}")
    public Result<OrderVO> detail(@PathVariable("orderId") Long orderId) {
        OrderVO vo = orderService.detail(orderId, null, true);
        List<Long> allowed = resolveScope(null);
        if (!allowed.contains(vo.getVenueId())) {
            throw new BizException(ResultCode.FORBIDDEN, "该订单不属于您的门店");
        }
        return Result.success(vo);
    }

    @Operation(summary = "待审核退款单分页")
    @GetMapping("/refund/page")
    public Result<PageResult<RefundVO>> refundPage(
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") long pageSize) {
        List<Long> allowed = resolveScope(null);
        if (allowed.isEmpty()) {
            return Result.success(PageResult.empty(PageQuery.safePageNum(pageNum), PageQuery.safePageSize(pageSize)));
        }
        return Result.success(refundService.pageForAuditInVenues(allowed, status,
                PageQuery.safePageNum(pageNum), PageQuery.safePageSize(pageSize)));
    }

    @Operation(summary = "退款审核", description = "通过则退款并归还名额；驳回则订单回到待使用")
    @PostMapping("/refund/{refundId}/audit")
    public Result<RefundVO> audit(@PathVariable("refundId") Long refundId,
                                  @RequestParam("approve") boolean approve,
                                  @RequestParam(value = "remark", required = false) String remark) {
        List<Long> allowed = resolveScope(null);
        RefundVO vo = refundService.detail(refundId);
        if (!allowed.contains(vo.getVenueId())) {
            throw new BizException(ResultCode.FORBIDDEN, "该退款单不属于您的门店");
        }
        return Result.success(refundService.audit(refundId, approve,
                UserContext.requireUserId(), remark));
    }

    @Operation(summary = "本店经营看板", description = "今日订单数、待核销数、成交额、待审退款")
    @GetMapping("/dashboard")
    public Result<java.util.Map<String, Object>> dashboard() {
        List<Long> allowed = resolveScope(null);
        return Result.success(orderService.merchantOverview(allowed));
    }

    /**
     * 计算本次查询可访问的门店范围。
     * <p>管理员必须显式传 venueIds（平台视角不限定门店）；普通商家一律以服务端查到的
     * 名下门店为准，前端传什么都不采信。</p>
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
