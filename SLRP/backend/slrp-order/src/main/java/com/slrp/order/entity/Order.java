package com.slrp.order.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 订单主表。
 * <p>项目名、门店名、地址、场次时间全部冗余存储——订单是历史凭证，
 * 后续商家改名或项目下架都不应影响已成交订单的展示。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_order")
public class Order extends BaseEntity {

    private Long id;

    private String orderNo;

    private Long userId;

    private Long venueId;

    private Long activityId;

    private Long sessionId;

    /* ========== 冗余快照 ========== */

    private String activityTitle;

    private String activityCover;

    private String venueName;

    private String venueAddress;

    private LocalDate sessionDate;

    private LocalTime startTime;

    private LocalTime endTime;

    /* ========== 金额 ========== */

    private Integer peopleCount;

    private BigDecimal unitPrice;

    private BigDecimal totalAmount;

    private BigDecimal discountAmount;

    private BigDecimal payAmount;

    private Long couponId;

    /** 0 待支付 1 待使用 2 已取消 3 已完成 4 已评价 5 退款中 6 已退款 */
    private Integer status;

    /* ========== 联系信息 ========== */

    private String contactName;

    private String contactPhone;

    private String remark;

    /* ========== 核销 ========== */

    private String verifyCode;

    private LocalDateTime verifyTime;

    private Long verifierId;

    /* ========== 时间轴 ========== */

    private LocalDateTime payTime;

    private LocalDateTime cancelTime;

    private String cancelReason;

    private LocalDateTime expireTime;

    private LocalDateTime finishTime;
}
