package com.slrp.order.controller;

import com.slrp.common.context.UserContext;
import com.slrp.common.result.PageQuery;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.order.dto.ReviewCreateDTO;
import com.slrp.order.dto.ReviewFollowUpDTO;
import com.slrp.order.dto.ReviewUpdateDTO;
import com.slrp.order.dto.ReviewVO;
import com.slrp.order.service.ReviewService;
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
 * C 端评价接口。
 */
@Tag(name = "评价", description = "晒单评价、评价列表")
@RestController
@RequestMapping("/review")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @Operation(summary = "提交评价", description = "仅已核销（已完成）的订单可评价，一单一评")
    @PostMapping
    public Result<ReviewVO> create(@Valid @RequestBody ReviewCreateDTO dto) {
        return Result.success(reviewService.create(UserContext.requireUserId(), dto));
    }

    @Operation(summary = "项目评价列表")
    @GetMapping("/activity/{activityId}")
    public Result<PageResult<ReviewVO>> pageByActivity(
            @PathVariable("activityId") Long activityId,
            @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") long pageSize) {
        return Result.success(reviewService.pageByActivity(activityId, PageQuery.safePageNum(pageNum), PageQuery.safePageSize(pageSize)));
    }

    @Operation(summary = "门店评价列表")
    @GetMapping("/venue/{venueId}")
    public Result<PageResult<ReviewVO>> pageByVenue(
            @PathVariable("venueId") Long venueId,
            @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") long pageSize) {
        return Result.success(reviewService.pageByVenue(venueId, PageQuery.safePageNum(pageNum), PageQuery.safePageSize(pageSize)));
    }

    @Operation(summary = "修改评价", description = "仅本人可修改，发布后 30 天内、最多修改 3 次")
    @PutMapping("/{reviewId}")
    public Result<ReviewVO> update(@PathVariable("reviewId") Long reviewId,
                                   @Valid @RequestBody ReviewUpdateDTO dto) {
        return Result.success(reviewService.update(UserContext.requireUserId(), reviewId, dto));
    }

    @Operation(summary = "追加评价（追评）", description = "仅本人可追评，每条评价只能追评一次，发布后 30 天内")
    @PostMapping("/{reviewId}/follow-up")
    public Result<ReviewVO> followUp(@PathVariable("reviewId") Long reviewId,
                                     @Valid @RequestBody ReviewFollowUpDTO dto) {
        return Result.success(reviewService.followUp(UserContext.requireUserId(), reviewId, dto));
    }

    @Operation(summary = "我的评价列表")
    @GetMapping("/mine")
    public Result<List<ReviewVO>> mine() {
        return Result.success(reviewService.listByUser(UserContext.requireUserId()));
    }
}
