package com.slrp.venue.controller;

import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.venue.dto.ActivityQuery;
import com.slrp.venue.dto.ActivityVO;
import com.slrp.venue.dto.SessionVO;
import com.slrp.venue.service.ActivityService;
import com.slrp.venue.service.RefundRuleService;
import com.slrp.venue.service.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 体验项目接口（C 端）。
 */
@Tag(name = "体验项目", description = "项目列表 / 详情 / 场次日历 / 退改规则")
@RestController
@RequestMapping("/activity")
@RequiredArgsConstructor
public class ActivityController {

    private final ActivityService activityService;
    private final SessionService sessionService;
    private final RefundRuleService refundRuleService;

    @Operation(summary = "项目分页列表")
    @GetMapping("/page")
    public Result<PageResult<ActivityVO>> page(ActivityQuery query) {
        return Result.success(activityService.page(query));
    }

    @Operation(summary = "项目详情（含图集与未来 14 天场次）")
    @GetMapping("/{activityId}")
    public Result<ActivityVO> detail(@PathVariable Long activityId,
                                     @RequestParam(required = false) BigDecimal latitude,
                                     @RequestParam(required = false) BigDecimal longitude) {
        return Result.success(activityService.detail(activityId, latitude, longitude));
    }

    @Operation(summary = "场次日历", description = "按日期分组返回，days 默认 14、最大 30")
    @GetMapping("/{activityId}/calendar")
    public Result<Map<String, List<SessionVO>>> calendar(@PathVariable Long activityId,
                                                         @RequestParam(required = false) Integer days) {
        return Result.success(sessionService.calendar(activityId, days));
    }

    @Operation(summary = "37 格日历", description = "前天 ~ 今天+34，分 PAST / ONSALE / COMING_SOON / UNKNOWN 四段")
    @GetMapping("/{activityId}/calendar-days")
    public Result<List<com.slrp.venue.dto.CalendarDayVO>> calendarDays(@PathVariable Long activityId) {
        return Result.success(sessionService.calendarDays(activityId));
    }

    @Operation(summary = "退改规则说明", description = "供详情页展示「提前多久退、扣多少」")
    @GetMapping("/{activityId}/refund-rule")
    public Result<String> refundRule(@PathVariable Long activityId,
                                     @RequestParam(required = false) Long venueId) {
        return Result.success(refundRuleService.describe(activityId, venueId));
    }
}
