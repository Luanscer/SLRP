package com.slrp.venue.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 场次新增 / 修改入参（商家手工排期）。
 */
@Data
public class SessionSaveDTO implements Serializable {

    private Long id;

    @NotNull(message = "项目 ID 不能为空")
    private Long activityId;

    @NotNull(message = "场次日期不能为空")
    private LocalDate sessionDate;

    @NotNull(message = "开始时间不能为空")
    private LocalTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalTime endTime;

    @NotNull(message = "总名额不能为空")
    @Min(value = 1, message = "总名额至少 1")
    private Integer totalSeats;

    @NotNull(message = "价格不能为空")
    @DecimalMin(value = "0.00", message = "价格不能为负")
    private BigDecimal price;

    @Min(value = 0, message = "最低成团人数不能为负")
    private Integer minGroupSize;

    @Size(max = 255, message = "场次备注最多 255 字")
    private String remark;

    /** 1 开放 2 已满 3 停止 */
    private Integer status;
}
