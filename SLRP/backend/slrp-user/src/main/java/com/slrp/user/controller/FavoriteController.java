package com.slrp.user.controller;

import com.slrp.common.context.UserContext;
import com.slrp.common.result.PageQuery;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.user.entity.BrowseHistory;
import com.slrp.user.entity.Favorite;
import com.slrp.user.service.FavoriteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 收藏与足迹接口。
 */
@Tag(name = "收藏与足迹")
@RestController
@RequestMapping("/favorite")
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteService favoriteService;

    @Operation(summary = "收藏 / 取消收藏", description = "幂等切换，返回 true 表示当前已收藏")
    @PostMapping("/{activityId}/toggle")
    public Result<Boolean> toggle(@PathVariable Long activityId) {
        return Result.success(favoriteService.toggle(UserContext.requireUserId(), activityId));
    }

    @Operation(summary = "是否已收藏")
    @GetMapping("/{activityId}/status")
    public Result<Boolean> status(@PathVariable Long activityId) {
        return Result.success(favoriteService.isFavorite(UserContext.getUserId(), activityId));
    }

    @Operation(summary = "项目收藏数")
    @GetMapping("/{activityId}/count")
    public Result<Long> count(@PathVariable Long activityId) {
        return Result.success(favoriteService.countByActivity(activityId));
    }

    @Operation(summary = "我的收藏（分页）")
    @GetMapping("/page")
    public Result<PageResult<Favorite>> page(@RequestParam(defaultValue = "1") long pageNum,
                                             @RequestParam(defaultValue = "10") long pageSize) {
        var page = favoriteService.page(UserContext.requireUserId(), PageQuery.safePageNum(pageNum), PageQuery.safePageSize(pageSize));
        return Result.success(PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(), page.getRecords()));
    }

    @Operation(summary = "记录浏览足迹", description = "同一项目重复浏览只更新时间，不产生新记录")
    @PutMapping("/browse/{activityId}")
    public Result<Void> recordBrowse(@PathVariable Long activityId,
                                     @RequestParam(required = false) Long venueId) {
        favoriteService.recordBrowse(UserContext.getUserId(), activityId, venueId);
        return Result.success();
    }

    @Operation(summary = "最近浏览")
    @GetMapping("/browse/recent")
    public Result<List<BrowseHistory>> recent(@RequestParam(defaultValue = "10") int limit) {
        return Result.success(favoriteService.recentBrowse(UserContext.requireUserId(), limit));
    }

    @Operation(summary = "清空足迹")
    @DeleteMapping("/browse")
    public Result<Void> clearBrowse() {
        favoriteService.clearBrowse(UserContext.requireUserId());
        return Result.success();
    }
}
