package com.slrp.user.controller;

import com.slrp.common.context.UserContext;
import com.slrp.common.result.Result;
import com.slrp.user.service.ReminderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 开售提醒接口：按「用户 + 项目 + 日期」订阅，开售当天发站内消息。
 */
@Tag(name = "开售提醒")
@RestController
@RequestMapping("/reminder")
@RequiredArgsConstructor
public class ReminderController {

    private final ReminderService reminderService;

    @Operation(summary = "订阅开售提醒", description = "仅未开售日期可订阅，重复订阅幂等")
    @PostMapping("/subscribe")
    public Result<Void> subscribe(@RequestParam("activityId") Long activityId,
                                  @RequestParam("remindDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate remindDate) {
        reminderService.subscribe(UserContext.requireUserId(), activityId, remindDate);
        return Result.success();
    }

    @Operation(summary = "取消开售提醒")
    @DeleteMapping("/subscribe")
    public Result<Void> cancel(@RequestParam("activityId") Long activityId,
                               @RequestParam("remindDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate remindDate) {
        reminderService.cancel(UserContext.requireUserId(), activityId, remindDate);
        return Result.success();
    }

    @Operation(summary = "我的提醒日期", description = "返回该项目下已订阅提醒的日期（yyyy-MM-dd）")
    @GetMapping("/dates")
    public Result<List<String>> dates(@RequestParam("activityId") Long activityId) {
        List<String> dates = reminderService.listDates(UserContext.requireUserId(), activityId)
                .stream().map(LocalDate::toString).collect(Collectors.toList());
        return Result.success(dates);
    }
}
