package com.slrp.user.task;

import com.slrp.user.service.CouponService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 优惠券过期处理。
 * <p>每小时把到期但状态仍为「未使用」的用户券置为「已过期」，
 * 避免每次查询券包都要实时比较时间（也让「已过期」筛选走索引）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CouponExpireTask {

    private final CouponService couponService;

    @Scheduled(cron = "0 5 * * * ?")
    public void expire() {
        int count = couponService.expireCoupons();
        if (count > 0) {
            log.info("优惠券过期处理完成，共 {} 张", count);
        }
    }
}
