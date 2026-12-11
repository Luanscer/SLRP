package com.slrp.venue.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 场次视图对象（C 端日历用）。
 * <p>包含「剩余名额是否充足」「是否已过截止时间」等前端直接可用的判定结果，
 * 避免前端重复计算时间。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionVO implements Serializable {

    private Long id;

    private Long activityId;

    private Long venueId;

    private LocalDate sessionDate;

    private LocalTime startTime;

    private LocalTime endTime;

    private Integer totalSeats;

    private Integer remainingSeats;

    /** 已售名额 = total - remaining */
    private Integer soldSeats;

    private BigDecimal price;

    private Integer minGroupSize;

    /** 1 开放 2 已满 3 停止 4 已结束 */
    private Integer status;

    private String statusText;

    /** 是否可下单（综合状态、余量、截止时间） */
    private Boolean bookable;

    /** 前端的展示文案，如「19:00-21:00 剩 3 位」 */
    private String label;

    /** 按日期分组时的日期标签，如「今天」「明天」「10-15 周三」 */
    private String dateLabel;
}
