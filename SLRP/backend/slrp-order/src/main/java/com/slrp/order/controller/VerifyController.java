package com.slrp.order.controller;

import com.slrp.common.annotation.RequireRole;
import com.slrp.common.constant.CommonConstants;
import com.slrp.common.context.UserContext;
import com.slrp.common.result.PageQuery;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.order.dto.OrderVO;
import com.slrp.order.entity.Order;
import com.slrp.order.entity.VerifyRecord;
import com.slrp.order.service.OrderService;
import com.slrp.order.service.VerifyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 到场核销。
 *
 * <p><b>核销是线下业务的收口动作</b>：订单从「待使用」变「已完成」只能在这里发生，
 * 而且必须由门店操作员完成。所以整类限定商家/管理员，普通用户即使知道核销码也不该自己核销
 * ——他自己能核销就能绕过「必须到场」这个业务前提。</p>
 */
@Tag(name = "核销", description = "扫核销码/输订单号核销")
@RestController
@RequestMapping("/verify")
@RequiredArgsConstructor
@RequireRole({CommonConstants.ROLE_MERCHANT, CommonConstants.ROLE_ADMIN})
public class VerifyController {

    private final VerifyService verifyService;
    private final OrderService orderService;

    @Operation(summary = "按核销码核销", description = "输入 8 位核销码，重复核销会被拒绝")
    @PostMapping("/code")
    public Result<OrderVO> verifyByCode(@RequestParam("verifyCode") String verifyCode,
                                        @RequestParam(value = "venueId", required = false) Long venueId) {
        return Result.success(verifyService.verifyByCode(verifyCode,
                UserContext.requireUserId(), venueId));
    }

    @Operation(summary = "按订单号核销")
    @PostMapping("/order-no")
    public Result<OrderVO> verifyByOrderNo(@RequestParam("orderNo") String orderNo,
                                           @RequestParam(value = "venueId", required = false) Long venueId) {
        return Result.success(verifyService.verifyByOrderNo(orderNo,
                UserContext.requireUserId(), venueId));
    }

    @Operation(summary = "核销记录分页")
    @GetMapping("/records")
    public Result<PageResult<VerifyRecord>> records(
            @RequestParam(value = "venueId", required = false) Long venueId,
            @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") long pageSize) {
        return Result.success(verifyService.pageRecords(venueId, PageQuery.safePageNum(pageNum), PageQuery.safePageSize(pageSize)));
    }

    @Operation(summary = "待核销订单列表", description = "商家到店当天要核销的订单")
    @GetMapping("/pending")
    public Result<List<Order>> pending(@RequestParam(value = "venueId", required = false) Long venueId) {
        return Result.success(verifyService.listPendingVerify(venueId));
    }

    @Operation(summary = "核销前查询订单", description = "扫出核销码后先展示订单信息让操作员确认，避免核错")
    @GetMapping("/preview")
    public Result<OrderVO> preview(@RequestParam("verifyCode") String verifyCode) {
        return Result.success(orderService.toVO(orderService.requireByVerifyCode(verifyCode)));
    }
}
