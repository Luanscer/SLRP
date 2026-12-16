package com.slrp.venue.controller;

import com.slrp.common.annotation.RequireRole;
import com.slrp.common.constant.CommonConstants;
import com.slrp.common.context.LoginUser;
import com.slrp.common.context.UserContext;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import com.slrp.venue.dto.ActivitySaveDTO;
import com.slrp.venue.dto.ActivityVO;
import com.slrp.venue.dto.VenueVO;
import com.slrp.venue.service.ActivityService;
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
 * 体验项目管理接口（B 端商家）。
 */
@Tag(name = "商家-项目管理", description = "商家维护自己的体验项目")
@RestController
@RequestMapping("/merchant/activity")
@RequireRole({CommonConstants.ROLE_MERCHANT, CommonConstants.ROLE_ADMIN})
@RequiredArgsConstructor
public class MerchantActivityController {

    private final ActivityService activityService;
    private final VenueService venueService;

    @Operation(summary = "我的项目列表", description = "status 可选：0 待上架 1 已上架 2 已下架")
    @GetMapping("/list")
    public Result<List<ActivityVO>> list(@RequestParam(required = false) Integer status) {
        return Result.success(activityService.listByMerchantVenues(myVenueIds(), status));
    }

    @Operation(summary = "项目详情（商家视角）")
    @GetMapping("/{activityId}")
    public Result<ActivityVO> detail(@PathVariable Long activityId) {
        ActivityVO vo = activityService.detail(activityId, null, null);
        assertOwned(vo.getVenueId());
        return Result.success(vo);
    }

    @Operation(summary = "新增 / 修改项目")
    @PostMapping("/save")
    public Result<Long> save(@Valid @RequestBody ActivitySaveDTO dto) {
        assertOwned(dto.getVenueId());
        return Result.success(activityService.save(dto));
    }

    @Operation(summary = "上架 / 下架", description = "status 0 待上架 1 已上架 2 已下架")
    @PutMapping("/{activityId}/status")
    public Result<Boolean> changeStatus(@PathVariable Long activityId,
                                        @RequestParam Integer status) {
        assertOwned(activityService.detail(activityId, null, null).getVenueId());
        activityService.changeStatus(activityId, status);
        return Result.success(Boolean.TRUE);
    }

    /**
     * 当前商家名下的门店 ID 集合。管理员暂不支持该接口（需具体指定门店）。
     */
    private List<Long> myVenueIds() {
        LoginUser user = UserContext.require();
        if (user.isAdmin()) {
            throw new BizException(ResultCode.FORBIDDEN, "管理员请使用平台项目管理接口");
        }
        if (user.getMerchantId() == null) {
            throw new BizException(ResultCode.MERCHANT_NOT_FOUND, "当前账号未绑定商家");
        }
        return venueService.listByMerchant(user.getMerchantId(), null)
                .stream().map(VenueVO::getId).toList();
    }

    private void assertOwned(Long venueId) {
        LoginUser user = UserContext.require();
        if (user.isAdmin()) {
            return;
        }
        if (user.getMerchantId() == null) {
            throw new BizException(ResultCode.MERCHANT_NOT_FOUND, "当前账号未绑定商家");
        }
        if (venueId == null) {
            throw new BizException(ResultCode.VENUE_NOT_FOUND);
        }
        VenueVO venue = venueService.detail(venueId, null, null);
        if (!user.getMerchantId().equals(venue.getMerchantId())) {
            throw new BizException(ResultCode.FORBIDDEN, "无权操作其他门店的项目");
        }
    }
}
