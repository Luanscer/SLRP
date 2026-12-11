package com.slrp.venue.dto;

import com.slrp.common.result.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 体验项目列表查询条件。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ActivityQuery extends PageQuery {

    /** 关键词，模糊匹配标题、副标题 */
    private String keyword;

    private Long categoryId;

    private Long venueId;

    private String city;

    /** 价格区间 */
    private BigDecimal minPrice;

    private BigDecimal maxPrice;

    /** 用户当前位置，传入后按距离升序 */
    private BigDecimal latitude;

    private BigDecimal longitude;

    /**
     * 排序：default 综合 / price_asc / price_desc / sales 销量 / rating 评分 / distance 距离
     */
    private String sortBy;

    /** 只查已上架（C 端强制 true，B 端可传 false 看全部） */
    private Boolean onlyOnline = Boolean.TRUE;
}
