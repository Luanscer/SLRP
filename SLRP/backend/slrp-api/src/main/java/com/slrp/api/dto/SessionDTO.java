package com.slrp.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 场次信息（跨服务只读快照）。
 * <p>order-service 下单前通过 venue-service 获取，用于校验时间、库存、价格；
 * 下单成功后会把标题、日期、时段等冗余写入 t_order，避免后续查询再跨服务。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionDTO implements Serializable {

    private Long id;

    private Long activityId;

    private Long venueId;

    private LocalDate sessionDate;

    private LocalTime startTime;

    private LocalTime endTime;

    /** 场次总名额 */
    private Integer totalSeats;

    /** 剩余名额 */
    private Integer remainingSeats;

    /** 单场次售价（可能因黄金时段高于项目标准价） */
    private BigDecimal price;

    /** 1 开放 2 已满 3 停止 4 已结束 */
    private Integer status;

    /** 最低成团人数，null 或 0 表示不拼场 */
    private Integer minGroupSize;

    /* ---------- 冗余的展示字段，由 venue-service 装配 ---------- */

    private String activityTitle;

    private String venueName;

    private Integer durationMinutes;

    /** 场次开始时间戳（用于快速判断是否已过期） */
    private LocalDateTime startDateTime;

    public LocalDateTime resolveStartDateTime() {
        if (startDateTime != null) {
            return startDateTime;
        }
        if (sessionDate == null || startTime == null) {
            return null;
        }
        return LocalDateTime.of(sessionDate, startTime);
    }
}
