package com.slrp.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理端优惠券模板保存请求。
 */
@Data
public class CouponSaveDTO {

    /** 为空表示新增，否则为修改 */
    private Long id;

    @NotBlank(message = "券名称不能为空")
    @Size(max = 100, message = "券名称最多 100 个字")
    private String title;

    /** 1 满减 2 折扣 */
    private Integer type;

    /** 使用门槛，0 表示无门槛 */
    private java.math.BigDecimal threshold;

    /** 满减面额；折扣时为折扣率，例如 0.85 */
    private java.math.BigDecimal value;

    /** 发行总量，0 表示不限 */
    private Integer totalCount;

    /** 每人限领张数 */
    private Integer limitPerUser;

    /** 限定门店，null 表示全平台通用 */
    private Long limitVenueId;

    /** yyyy-MM-dd HH:mm:ss */
    private java.time.LocalDateTime startTime;

    private java.time.LocalDateTime endTime;

    /** 0 停用 1 启用 */
    private Integer status;

    @Size(max = 255, message = "备注最多 255 字")
    private String remark;
}
