package com.slrp.order.dto;

import com.slrp.common.result.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 订单分页查询条件。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OrderQuery extends PageQuery {

    /** 0 待支付 1 待使用 2 已取消 3 已完成 4 已评价 5 退款中 6 已退款 */
    private Integer status;

    /** 是否只看进行中（待支付 + 待使用） */
    private Boolean ongoing;

    private Long venueId;

    private Long activityId;

    private String keyword;

    /** 场次日期区间 */
    private LocalDate dateFrom;

    private LocalDate dateTo;

    /** 管理端/商家端：按手机号或订单号检索 */
    private String contactPhone;
}
