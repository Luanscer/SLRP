package com.slrp.venue.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 退改规则新增 / 修改入参。
 *
 * <p>不再直接绑定 RefundRule 实体，避免客户端传入不属于该接口的字段；
 * 业务层面的「min &lt; max」「min &gt;= 0」等区间校验仍由 Service 统一负责。</p>
 */
@Data
public class RefundRuleSaveDTO implements Serializable {

    /** 修改时必填，新增为空 */
    private Long id;

    @NotBlank(message = "规则名称不能为空")
    @Size(max = 100, message = "规则名称最多 100 字")
    private String ruleName;

    /** 适用门店，null 为平台默认 */
    private Long venueId;

    /** 适用项目，null 为该门店通用 */
    private Long activityId;

    @NotNull(message = "区间下界不能为空")
    @Min(value = 0, message = "小时数不能为负")
    @Max(value = 100000, message = "小时数最大 100000")
    private Integer minHoursBefore;

    @NotNull(message = "区间上界不能为空")
    @Min(value = 1, message = "小时数不能为负")
    @Max(value = 100000, message = "小时数最大 100000")
    private Integer maxHoursBefore;

    @NotNull(message = "手续费率不能为空")
    @DecimalMin(value = "0.00", message = "扣费比例必须在 0~1 之间")
    @DecimalMax(value = "1.00", message = "扣费比例必须在 0~1 之间")
    private BigDecimal feeRate;

    /** 0 停用 1 启用 */
    private Integer status;
}
