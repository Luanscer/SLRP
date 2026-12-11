package com.slrp.venue.controller;

import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.venue.dto.ActivityVO;
import com.slrp.venue.dto.VenueQuery;
import com.slrp.venue.dto.VenueVO;
import com.slrp.venue.service.ActivityService;
import com.slrp.venue.service.VenueService;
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

/**
 * 门店接口（C 端）。
 */
@Tag(name = "门店", description = "门店列表 / 详情")
@RestController
@RequestMapping("/venue")
@RequiredArgsConstructor
public class VenueController {

    private final VenueService venueService;
    private final ActivityService activityService;

    @Operation(summary = "门店分页列表", description = "支持城市、关键词、距离排序；传经纬度则返回距离并可按距离升序")
    @GetMapping("/page")
    public Result<PageResult<VenueVO>> page(VenueQuery query) {
        return Result.success(venueService.page(query));
    }

    @Operation(summary = "门店详情")
    @GetMapping("/{venueId}")
    public Result<VenueVO> detail(@PathVariable Long venueId,
                                  @RequestParam(required = false) BigDecimal latitude,
                                  @RequestParam(required = false) BigDecimal longitude) {
        return Result.success(venueService.detail(venueId, latitude, longitude));
    }

    @Operation(summary = "门店下的在售项目")
    @GetMapping("/{venueId}/activities")
    public Result<List<ActivityVO>> activities(@PathVariable Long venueId) {
        return Result.success(activityService.listByVenue(venueId, true));
    }
}
