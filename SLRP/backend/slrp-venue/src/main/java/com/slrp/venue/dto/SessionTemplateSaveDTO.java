package com.slrp.venue.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalTime;

/**
 * 场次周模板入参。
 */
@Data
public class SessionTemplateSaveDTO implements Serializable {

    private Long id;

    @NotNull(message = "项目 ID 不能为空")
    private Long activityId;

    @NotNull(message = "星期几不能为空")
    @Min(value = 1, message = "星期几取值 1-7")
    @Max(value = 7, message = "星期几取值 1-7")
    private Integer dayOfWeek;

    @NotNull(message = "开始时间不能为空")
    private LocalTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalTime endTime;

    @NotNull(message = "每场名额不能为空")
    @Min(value = 1, message = "每场名额至少 1")
    private Integer totalSeats;

    @NotNull(message = "价格不能为空")
    @DecimalMin(value = "0.00", message = "价格不能为负")
    private BigDecimal price;

    @Min(value = 0, message = "最低成团人数不能为负")
    private Integer minGroupSize;

    /** 0 停用 1 启用 */
    private Integer status;
}
