package com.slrp.venue.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 体验项目新增 / 修改入参。
 */
@Data
public class ActivitySaveDTO implements Serializable {

    private Long id;

    @NotNull(message = "所属门店不能为空")
    private Long venueId;

    @NotNull(message = "品类不能为空")
    private Long categoryId;

    @NotBlank(message = "项目名称不能为空")
    @Size(max = 100, message = "项目名称最多 100 字")
    private String title;

    @Size(max = 200, message = "副标题最多 200 字")
    private String subtitle;

    @Size(max = 255, message = "封面图地址最多 255 字")
    private String coverImage;

    @Size(max = 1000, message = "项目图集地址过长，最多 1000 字")
    private String images;

    private String description;

    @Size(max = 500, message = "亮点标签最多 500 字")
    private String highlights;

    @Min(value = 1, message = "体验时长至少 1 分钟")
    private Integer durationMinutes;

    @Min(value = 1, message = "最少成行人数至少 1")
    private Integer minPeople;

    @Min(value = 1, message = "单场最大人数至少 1")
    @Max(value = 50, message = "单场最大人数最多 50 人")
    private Integer maxPeople;

    @NotNull(message = "标准单价不能为空")
    @DecimalMin(value = "0.00", message = "单价不能为负")
    private BigDecimal price;

    @DecimalMin(value = "0.00", message = "原价不能为负")
    private BigDecimal originalPrice;

    @Min(value = 0, message = "最低成团人数不能为负")
    @Max(value = 50, message = "最低成团人数最多 50 人")
    private Integer minGroupSize;

    private Long refundRuleId;

    @Min(value = 0, message = "提前预约小时数不能为负")
    @Max(value = 720, message = "提前预约小时数最多 720 小时")
    private Integer advanceHours;

    /** 0 待上架 1 已上架 2 已下架 */
    private Integer status;
}
