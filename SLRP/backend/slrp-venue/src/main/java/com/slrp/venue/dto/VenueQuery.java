package com.slrp.venue.dto;

import com.slrp.common.result.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 门店列表查询条件。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class VenueQuery extends PageQuery {

    /** 关键词，模糊匹配门店名或地址 */
    private String keyword;

    private String city;

    private String district;

    /** 品类筛选：只看该品类下门店 */
    private Long categoryId;

    /**
     * 用户当前经纬度。传入后按距离升序排列。
     */
    private BigDecimal latitude;

    private BigDecimal longitude;

    /** 最大距离（km），0 或空表示不限 */
    private Double maxDistanceKm;

    /** 排序方式：default 综合 / distance 距离 / rating 评分 / sales 销量 */
    private String sortBy;

    /** 只看营业中，默认 true */
    private Boolean onlyOpen = Boolean.TRUE;
}
