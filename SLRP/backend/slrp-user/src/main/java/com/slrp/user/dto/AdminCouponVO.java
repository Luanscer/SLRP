package com.slrp.user.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端优惠券模板视图：模板字段 + 领取 / 核销统计。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminCouponVO {

    private Long id;

    private String title;

    /** 1 满减 2 折扣 */
    private Integer type;

    private BigDecimal threshold;

    private BigDecimal value;

    /** 发行总量，0 表示不限 */
    private Integer totalCount;

    private Integer remainCount;

    private Integer limitPerUser;

    private Long limitVenueId;

    private String limitVenueName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Integer status;

    private String remark;

    /** 已领取张数 */
    private Long receivedCount;

    /** 已核销张数 */
    private Long usedCount;

    private LocalDateTime createTime;
}
