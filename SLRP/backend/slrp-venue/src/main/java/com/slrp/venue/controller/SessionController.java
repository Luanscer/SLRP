package com.slrp.venue.controller;

import com.slrp.common.result.Result;
import com.slrp.venue.dto.SessionVO;
import com.slrp.venue.service.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 场次接口（C 端：下单页展示所选场次）。
 */
@Tag(name = "场次", description = "场次详情")
@RestController
@RequestMapping("/session")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;

    @Operation(summary = "场次详情", description = "下单确认页根据 sessionId 拉取时段、余量、价格")
    @GetMapping("/{sessionId}")
    public Result<SessionVO> detail(@PathVariable Long sessionId) {
        return Result.success(sessionService.detail(sessionId));
    }
}
