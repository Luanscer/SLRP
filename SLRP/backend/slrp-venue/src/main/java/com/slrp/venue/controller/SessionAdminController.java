package com.slrp.venue.controller;

import com.slrp.common.annotation.RequireRole;
import com.slrp.common.constant.CommonConstants;
import com.slrp.common.context.LoginUser;
import com.slrp.common.context.UserContext;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import com.slrp.venue.dto.ActivityVO;
import com.slrp.venue.dto.SessionSaveDTO;
import com.slrp.venue.dto.SessionTemplateSaveDTO;
import com.slrp.venue.dto.SessionVO;
import com.slrp.venue.dto.VenueVO;
import com.slrp.venue.entity.SessionTemplate;
import com.slrp.venue.service.ActivityService;
import com.slrp.venue.service.SessionService;
import com.slrp.venue.service.VenueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 场次排期管理（B 端商家）—— 项目运营的核心工作台。
 */
@Tag(name = "商家-场次排期", description = "场次 CRUD、周模板、批量生成")
@RestController
@RequestMapping("/merchant/session")
@RequireRole({CommonConstants.ROLE_MERCHANT, CommonConstants.ROLE_ADMIN})
@RequiredArgsConstructor
public class SessionAdminController {

    private final SessionService sessionService;
    private final ActivityService activityService;
    private final VenueService venueService;

    @Operation(summary = "某项目的场次列表", description = "含已满/已结束，便于运营核对")
    @GetMapping("/list")
    public Result<List<SessionVO>> list(@RequestParam Long activityId,
                                        @RequestParam(required = false)
                                        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                        @RequestParam(required = false) Integer days) {
        assertOwned(activityId);
        return Result.success(sessionService.listForMerchant(activityId, from, days));
    }

    @Operation(summary = "新增 / 修改场次")
    @PostMapping("/save")
    public Result<Long> save(@Valid @RequestBody SessionSaveDTO dto) {
        assertOwned(dto.getActivityId());
        return Result.success(sessionService.save(dto));
    }

    @Operation(summary = "关闭场次", description = "已有预约的场次不允许关闭，需先处理订单")
    @PutMapping("/{sessionId}/close")
    public Result<Boolean> close(@PathVariable Long sessionId) {
        assertOwnedBySession(sessionId);
        sessionService.close(sessionId);
        return Result.success(Boolean.TRUE);
    }

    /* ==================== 周模板 ==================== */

    @Operation(summary = "某项目的周模板列表")
    @GetMapping("/template/list")
    public Result<List<SessionTemplate>> templates(@RequestParam Long activityId) {
        assertOwned(activityId);
        return Result.success(sessionService.listTemplates(activityId));
    }

    @Operation(summary = "新增 / 修改周模板", description = "dayOfWeek 1=周一 ... 7=周日")
    @PostMapping("/template/save")
    public Result<Long> saveTemplate(@Valid @RequestBody SessionTemplateSaveDTO dto) {
        assertOwned(dto.getActivityId());
        return Result.success(sessionService.saveTemplate(dto));
    }

    @Operation(summary = "删除周模板")
    @DeleteMapping("/template/{templateId}")
    public Result<Boolean> deleteTemplate(@PathVariable Long templateId) {
        sessionService.deleteTemplate(templateId);
        return Result.success(Boolean.TRUE);
    }

    @Operation(summary = "按模板批量生成场次",
            description = "按周模板为未来 days 天（默认 30，最大 30）生成场次，重复的自动跳过")
    @PostMapping("/generate")
    public Result<Integer> generate(@RequestParam Long activityId,
                                    @RequestParam(required = false)
                                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
                                    @RequestParam(required = false) Integer days) {
        assertOwned(activityId);
        return Result.success(sessionService.generateFromTemplate(activityId, fromDate, days));
    }

    /* ==================== 越权校验 ==================== */

    private void assertOwned(Long activityId) {
        LoginUser user = UserContext.require();
        if (user.isAdmin()) {
            return;
        }
        if (user.getMerchantId() == null) {
            throw new BizException(ResultCode.MERCHANT_NOT_FOUND, "当前账号未绑定商家");
        }
        ActivityVO activity = activityService.detail(activityId, null, null);
        VenueVO venue = venueService.detail(activity.getVenueId(), null, null);
        if (!user.getMerchantId().equals(venue.getMerchantId())) {
            throw new BizException(ResultCode.FORBIDDEN, "无权操作其他门店的场次");
        }
    }

    private void assertOwnedBySession(Long sessionId) {
        SessionVO session = sessionService.detail(sessionId);
        assertOwned(session.getActivityId());
    }
}
