package com.slrp.venue.controller;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.slrp.common.annotation.RequireRole;
import com.slrp.common.constant.CommonConstants;
import com.slrp.common.result.PageQuery;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.venue.dto.ActivityQuery;
import com.slrp.venue.dto.RefundRuleSaveDTO;
import com.slrp.venue.dto.ActivityVO;
import com.slrp.venue.dto.VenueQuery;
import com.slrp.venue.dto.VenueVO;
import com.slrp.venue.entity.Activity;
import com.slrp.venue.entity.Merchant;
import com.slrp.venue.entity.RefundRule;
import com.slrp.venue.mapper.ActivityMapper;
import com.slrp.venue.service.ActivityService;
import com.slrp.venue.service.MerchantService;
import com.slrp.venue.service.RefundRuleService;
import com.slrp.venue.service.VenueService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.beans.BeanUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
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
 * 平台管理接口（A 端管理员）。
 *
 * <p>包含商家入驻审核、全平台门店/项目巡检、退改规则维护。
 * 订单仲裁在 order-service 的 AdminOrderController，此处不重复。</p>
 */
@Tag(name = "管理员-平台管理", description = "商家审核、平台门店与项目、退改规则")
@RestController
@RequestMapping("/admin")
@RequireRole(CommonConstants.ROLE_ADMIN)
@RequiredArgsConstructor
public class AdminVenueController {

    private final MerchantService merchantService;
    private final VenueService venueService;
    private final ActivityService activityService;
    private final RefundRuleService refundRuleService;
    private final ActivityMapper activityMapper;

    /* ==================== 商家入驻审核 ==================== */

    @Operation(summary = "商家入驻申请分页", description = "auditStatus 0 待审核 1 通过 2 驳回")
    @GetMapping("/merchant/page")
    public Result<PageResult<Merchant>> merchantPage(@RequestParam(required = false) Integer auditStatus,
                                                     PageQuery query) {
        return Result.success(merchantService.page(auditStatus, query));
    }

    @Operation(summary = "审核商家入驻", description = "auditStatus 1 通过 2 驳回，驳回需填 remark")
    @PostMapping("/merchant/{merchantId}/audit")
    public Result<Boolean> auditMerchant(@PathVariable Long merchantId,
                                         @RequestParam Integer auditStatus,
                                         @RequestParam(required = false) String remark) {
        merchantService.audit(merchantId, auditStatus, remark);
        return Result.success(Boolean.TRUE);
    }

    /* ==================== 平台门店与项目 ==================== */

    @Operation(summary = "全平台门店列表（含下线）")
    @GetMapping("/venue/page")
    public Result<PageResult<VenueVO>> venuePage(@RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) String city,
                                                 PageQuery query) {
        VenueQuery q = new VenueQuery();
        q.setKeyword(keyword);
        q.setCity(city);
        q.setOnlyOpen(Boolean.FALSE);
        q.setPageNum(query.getPageNum());
        q.setPageSize(query.getPageSize());
        return Result.success(venueService.page(q));
    }

    @Operation(summary = "强制下线门店", description = "管理员可因违规强制下线")
    @PutMapping("/venue/{venueId}/offline")
    public Result<Boolean> offlineVenue(@PathVariable Long venueId) {
        venueService.changeStatus(venueId, 0);
        return Result.success(Boolean.TRUE);
    }

    @Operation(summary = "全平台项目列表（含下架）")
    @GetMapping("/activity/page")
    public Result<PageResult<ActivityVO>> activityPage(@RequestParam(required = false) String keyword,
                                                       @RequestParam(required = false) Long categoryId,
                                                       PageQuery query) {
        ActivityQuery q = new ActivityQuery();
        q.setKeyword(keyword);
        q.setCategoryId(categoryId);
        q.setOnlyOnline(Boolean.FALSE);
        q.setPageNum(query.getPageNum());
        q.setPageSize(query.getPageSize());
        return Result.success(activityService.page(q));
    }

    @Operation(summary = "强制下架项目")
    @PutMapping("/activity/{activityId}/offline")
    public Result<Boolean> offlineActivity(@PathVariable Long activityId) {
        activityMapper.update(null, new LambdaUpdateWrapper<Activity>()
                .eq(Activity::getId, activityId)
                .set(Activity::getStatus, 2));
        return Result.success(Boolean.TRUE);
    }

    /* ==================== 退改规则 ==================== */

    @Operation(summary = "退改规则列表", description = "activityId / venueId 均可选")
    @GetMapping("/refund-rule/list")
    public Result<List<RefundRule>> refundRules(@RequestParam(required = false) Long activityId,
                                                @RequestParam(required = false) Long venueId) {
        return Result.success(refundRuleService.listRules(activityId, venueId));
    }

    @Operation(summary = "新增 / 修改退改规则")
    @PostMapping("/refund-rule/save")
    public Result<Long> saveRefundRule(@Valid @RequestBody RefundRuleSaveDTO dto) {
        RefundRule rule = new RefundRule();
        BeanUtils.copyProperties(dto, rule);
        return Result.success(refundRuleService.saveRule(rule));
    }
}
