package com.slrp.venue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 体验项目（商品）。
 * <p>项目的 price 是标准价，具体场次可以有独立的价格（黄金时段上浮）。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_activity")
public class Activity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long venueId;

    private Long categoryId;

    private String title;

    private String subtitle;

    private String coverImage;

    private String images;

    private String description;

    /** 亮点标签，逗号分隔 */
    private String highlights;

    /** 体验时长（分钟） */
    private Integer durationMinutes;

    /** 最少成行人数 */
    private Integer minPeople;

    /** 单场最大人数 */
    private Integer maxPeople;

    /** 标准单价，场次可覆盖 */
    private BigDecimal price;

    private BigDecimal originalPrice;

    /** 最低成团人数，0 表示不拼场 */
    private Integer minGroupSize;

    private Long refundRuleId;

    /** 需提前预约小时数 */
    private Integer advanceHours;

    private BigDecimal rating;

    private Integer reviewCount;

    private Integer soldCount;

    /** 0 待上架 1 已上架 2 已下架 */
    private Integer status;
}
