package com.slrp.venue.controller;

import com.slrp.common.context.UserContext;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import com.slrp.venue.dto.MerchantApplyDTO;
import com.slrp.venue.entity.Merchant;
import com.slrp.venue.service.MerchantService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.beans.BeanUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商家入驻接口（B 端入口）。
 *
 * <p>注意：入驻申请是「普通用户 → 商家」的转换动作，
 * 因此提交时不要求 MERCHANT 角色，任何登录用户都可以申请。</p>
 */
@Tag(name = "商家入驻", description = "提交入驻申请 / 查看审核进度")
@RestController
@RequestMapping("/merchant/apply")
@RequiredArgsConstructor
public class MerchantApplyController {

    private final MerchantService merchantService;

    @Operation(summary = "提交入驻申请")
    @PostMapping
    public Result<Long> apply(@Valid @RequestBody MerchantApplyDTO dto) {
        // 申请人身份取登录上下文，不采信请求体：审核通过后要按这个 ID 升级角色
        Long applicantUserId = UserContext.requireUserId();
        Merchant merchant = new Merchant();
        BeanUtils.copyProperties(dto, merchant);
        return Result.success(merchantService.apply(applicantUserId, merchant));
    }

    @Operation(summary = "查看我的入驻资料与审核状态")
    @GetMapping("/mine")
    public Result<Merchant> mine() {
        // 待审核时用户还没绑定 merchantId，必须按申请人 userId 查；
        // 已通过的用户也返回其最新一条申请记录。
        Long applicantUserId = UserContext.requireUserId();
        Merchant merchant = merchantService.mine(applicantUserId);
        if (merchant == null) {
            throw new BizException(ResultCode.MERCHANT_NOT_FOUND, "尚未提交入驻申请");
        }
        return Result.success(merchant);
    }
}
