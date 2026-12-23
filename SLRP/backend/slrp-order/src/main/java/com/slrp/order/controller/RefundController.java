package com.slrp.order.controller;

import com.slrp.common.context.LoginUser;
import com.slrp.common.context.UserContext;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.PageQuery;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import com.slrp.order.dto.RefundApplyDTO;
import com.slrp.order.dto.RefundVO;
import com.slrp.order.service.RefundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * C 端退款申请与查询。
 *
 * <p>商家/管理员的退款审核走 {@link MerchantOrderController} 与 {@link AdminOrderController}，
 * 这里只做「用户看自己的」。</p>
 */
@Tag(name = "退款", description = "申请退款、退款进度")
@RestController
@RequestMapping("/refund")
@RequiredArgsConstructor
public class RefundController {

    private final RefundService refundService;

    @Operation(summary = "申请退款", description = "按阶梯规则自动计算手续费，提交后进入待审核")
    @PostMapping("/{orderId}/apply")
    public Result<RefundVO> apply(@PathVariable("orderId") Long orderId,
                                  @Valid @RequestBody RefundApplyDTO dto) {
        return Result.success(refundService.apply(orderId, UserContext.requireUserId(), dto));
    }

    @Operation(summary = "我的退款单分页")
    @GetMapping("/page")
    public Result<PageResult<RefundVO>> page(@RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                                             @RequestParam(value = "pageSize", defaultValue = "10") long pageSize) {
        return Result.success(refundService.pageByUser(UserContext.requireUserId(), PageQuery.safePageNum(pageNum), PageQuery.safePageSize(pageSize)));
    }

    @Operation(summary = "退款单详情", description = "普通用户只能查自己的；管理员可查全部")
    @GetMapping("/{refundId}")
    public Result<RefundVO> detail(@PathVariable("refundId") Long refundId) {
        RefundVO vo = refundService.detail(refundId);
        LoginUser user = UserContext.require();
        if (!user.isAdmin() && (vo.getUserId() == null || !vo.getUserId().equals(user.getUserId()))) {
            throw new BizException(ResultCode.FORBIDDEN, "无权查看他人的退款单");
        }
        return Result.success(vo);
    }
}
