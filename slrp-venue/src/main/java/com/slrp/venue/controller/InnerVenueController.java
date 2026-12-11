package com.slrp.venue.controller;

import com.slrp.api.dto.SessionDTO;
import com.slrp.api.dto.StockChangeDTO;
import com.slrp.common.result.Result;
import com.slrp.venue.service.SessionService;
import com.slrp.venue.service.VenueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 内部接口：仅供其他微服务通过 Feign 调用，网关不对外暴露 /inner/**。
 * <p>路径与 slrp-api 中的 {@link com.slrp.api.client.VenueClient} 严格对应，
 * 改动任一侧必须同步另一侧。</p>
 */
@Tag(name = "内部接口-场馆", description = "服务间调用，不对外暴露")
@RestController
@RequestMapping("/inner/venue")
@RequiredArgsConstructor
public class InnerVenueController {

    private final SessionService sessionService;
    private final VenueService venueService;

    @Operation(summary = "查询场次（下单前校验）")
    @GetMapping("/session/{id}")
    public Result<SessionDTO> getSession(@PathVariable("id") Long id) {
        return Result.success(sessionService.getSessionForOrder(id));
    }

    @Operation(summary = "批量查询场次")
    @PostMapping("/session/batch")
    public Result<List<SessionDTO>> listSessions(@RequestBody List<Long> sessionIds) {
        return Result.success(sessionService.listSessions(sessionIds));
    }

    @Operation(summary = "扣减场次库存", description = "条件更新，返回 false 表示名额不足")
    @PostMapping("/session/deduct")
    public Result<Boolean> deductStock(@RequestBody StockChangeDTO request) {
        return Result.success(sessionService.deductStock(request));
    }

    @Operation(summary = "归还场次库存")
    @PostMapping("/session/rollback")
    public Result<Boolean> rollbackStock(@RequestBody StockChangeDTO request) {
        return Result.success(sessionService.rollbackStock(request));
    }

    @Operation(summary = "核销后累加统计")
    @PostMapping("/session/verify-stat")
    public Result<Boolean> increaseVerifyStat(@RequestParam("sessionId") Long sessionId,
                                              @RequestParam("count") Integer count) {
        return Result.success(sessionService.increaseVerifyStat(sessionId, count));
    }

    @Operation(summary = "累加门店成交单数")
    @PostMapping("/venue/order-count")
    public Result<Boolean> increaseOrderCount(@RequestParam("venueId") Long venueId) {
        venueService.increaseOrderCount(venueId);
        return Result.success(Boolean.TRUE);
    }
}
