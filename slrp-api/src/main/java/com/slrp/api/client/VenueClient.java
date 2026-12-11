package com.slrp.api.client;

import com.slrp.api.dto.SessionDTO;
import com.slrp.api.dto.StockChangeDTO;
import com.slrp.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 调用 venue-service 的 Feign 客户端。
 */
@FeignClient(name = "slrp-venue", path = "/inner/venue", contextId = "venueClient")
public interface VenueClient {

    /**
     * 查询场次详情（含项目标题、门店名、时长等冗余字段），下单前校验用。
     */
    @GetMapping("/session/{id}")
    Result<SessionDTO> getSession(@PathVariable("id") Long id);

    /**
     * 批量查询场次。
     */
    @PostMapping("/session/batch")
    Result<List<SessionDTO>> listSessions(@RequestBody List<Long> sessionIds);

    /**
     * 扣减场次库存（原子操作）。
     * <p>venue-service 内部执行
     * {@code UPDATE t_session SET remaining_seats = remaining_seats - #{count}
     * WHERE id = #{sessionId} AND remaining_seats >= #{count}}，
     * 返回受影响行数 > 0 才算成功，从根本上杜绝超卖。</p>
     *
     * @return 成功返回 true；库存不足返回 false（不抛异常，便于下单流程回滚判断）
     */
    @PostMapping("/session/deduct")
    Result<Boolean> deductStock(@RequestBody StockChangeDTO request);

    /**
     * 归还场次库存（订单取消/超时/退款时调用）。幂等由 order-service 的状态机保证。
     */
    @PostMapping("/session/rollback")
    Result<Boolean> rollbackStock(@RequestBody StockChangeDTO request);

    /**
     * 核销后通知 venue-service 更新统计（可选，失败不影响核销主流程）。
     */
    @PostMapping("/session/verify-stat")
    Result<Boolean> increaseVerifyStat(@RequestParam("sessionId") Long sessionId,
                                       @RequestParam("count") Integer count);
}
