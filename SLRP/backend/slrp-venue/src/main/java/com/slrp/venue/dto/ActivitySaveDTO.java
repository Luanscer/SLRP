package com.slrp.venue.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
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
    private String title;

    private String subtitle;

    private String coverImage;

    private String images;

    private String description;

    private String highlights;

    @Min(value = 1, message = "体验时长至少 1 分钟")
    private Integer durationMinutes;

    @Min(value = 1, message = "最少成行人数至少 1")
    private Integer minPeople;

    @Min(value = 1, message = "单场最大人数至少 1")
    private Integer maxPeople;

    @NotNull(message = "标准单价不能为空")
    @DecimalMin(value = "0.00", message = "单价不能为负")
    private BigDecimal price;

    private BigDecimal originalPrice;

    private Integer minGroupSize;

    private Long refundRuleId;

    private Integer advanceHours;

    /** 0 待上架 1 已上架 2 已下架 */
    private Integer status;
}
