package com.slrp.venue.controller;

import com.slrp.common.annotation.RequireRole;
import com.slrp.common.constant.CommonConstants;
import com.slrp.common.context.LoginUser;
import com.slrp.common.context.UserContext;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import com.slrp.venue.dto.VenueQuery;
import com.slrp.venue.dto.VenueSaveDTO;
import com.slrp.venue.dto.VenueVO;
import com.slrp.venue.service.VenueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 门店管理接口（B 端商家）。
 *
 * <p><b>越权防护</b>：商家只能操作自己名下的门店。这里不信任前端传的 merchantId，
 * 一律取自登录上下文（网关解析 JWT 后透传）；
 * 只有管理员可以显式指定 merchantId 代运营。</p>
 */
@Tag(name = "商家-门店管理", description = "商家维护自己的门店")
@RestController
@RequestMapping("/merchant/venue")
@RequireRole({CommonConstants.ROLE_MERCHANT, CommonConstants.ROLE_ADMIN})
@RequiredArgsConstructor
public class MerchantVenueController {

    private final VenueService venueService;

    @Operation(summary = "我的门店列表")
    @GetMapping("/list")
    public Result<List<VenueVO>> list(@RequestParam(required = false) Integer status) {
        return Result.success(venueService.listByMerchant(currentMerchantId(null), status));
    }

    @Operation(summary = "门店详情（商家视角，可看下架门店）")
    @GetMapping("/{venueId}")
    public Result<VenueVO> detail(@PathVariable Long venueId) {
        VenueVO vo = venueService.detail(venueId, null, null);
        assertOwned(vo.getMerchantId());
        return Result.success(vo);
    }

    @Operation(summary = "新增 / 修改门店")
    @PostMapping("/save")
    public Result<Long> save(@Valid @RequestBody VenueSaveDTO dto) {
        Long merchantId = currentMerchantId(dto.getMerchantId());
        dto.setMerchantId(merchantId);
        if (dto.getId() != null) {
            assertOwned(venueService.detail(dto.getId(), null, null).getMerchantId());
        }
        return Result.success(venueService.save(dto));
    }

    @Operation(summary = "门店上下线", description = "status 0 下线 1 上线")
    @PutMapping("/{venueId}/status")
    public Result<Boolean> changeStatus(@PathVariable Long venueId,
                                       @RequestParam Integer status) {
        assertOwned(venueService.detail(venueId, null, null).getMerchantId());
        venueService.changeStatus(venueId, status);
        return Result.success(Boolean.TRUE);
    }

    /**
     * 解析当前请求应操作的商家 ID。
     *
     * @param explicit 管理员可显式传入，普通商家传了也会被覆盖
     */
    private Long currentMerchantId(Long explicit) {
        LoginUser user = UserContext.require();
        if (user.isAdmin()) {
            if (explicit == null) {
                throw new BizException(ResultCode.PARAM_ERROR, "管理员操作需指定 merchantId");
            }
            return explicit;
        }
        if (user.getMerchantId() == null) {
            throw new BizException(ResultCode.MERCHANT_NOT_FOUND, "当前账号未绑定商家");
        }
        return user.getMerchantId();
    }

    private void assertOwned(Long ownerMerchantId) {
        LoginUser user = UserContext.require();
        if (user.isAdmin()) {
            return;
        }
        if (ownerMerchantId == null || !ownerMerchantId.equals(user.getMerchantId())) {
            throw new BizException(ResultCode.FORBIDDEN, "无权操作其他商家的门店");
        }
    }
}
