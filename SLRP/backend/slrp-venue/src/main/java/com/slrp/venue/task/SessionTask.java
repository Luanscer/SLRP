package com.slrp.venue.task;

import com.slrp.venue.service.SessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 场次状态维护定时任务。
 *
 * <p>场次状态有两种推进方式：一是用户访问时惰性判断（{@code bookable} 方法），
 * 二是由本任务批量落库。前者保证「看到的都是对的」，后者保证
 * 「商家后台查统计时不把已开场的场次算成在售」。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionTask {

    private final SessionService sessionService;

    /**
     * 每分钟把已过开场时间的场次置为「已结束」。
     * <p>选每分钟而非每小时：场次密集时，超过开场时间一小时还显示「可预约」
     * 会直接导致用户下单失败。</p>
     */
    @Scheduled(cron = "0 * * * * ?")
    public void finishExpiredSessions() {
        try {
            sessionService.finishExpiredSessions();
        } catch (Exception e) {
            log.error("场次状态维护任务异常", e);
        }
    }
}
