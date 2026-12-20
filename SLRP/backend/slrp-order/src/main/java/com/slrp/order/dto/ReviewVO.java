package com.slrp.order.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 评价视图对象。
 */
@Data
public class ReviewVO implements Serializable {

    private Long id;

    private Long orderId;

    private String orderNo;

    private Long userId;

    /** 匿名评价时后端已替换为「匿名用户」 */
    private String userNickname;

    private String userAvatar;

    private Long venueId;

    private Long activityId;

    private String activityTitle;

    private Integer rating;

    private String content;

    private String images;

    private Boolean anonymous;

    private String reply;

    private LocalDateTime replyTime;

    private Integer status;

    /** 已修改次数 */
    private Integer editCount;

    /** 最近修改时间 */
    private LocalDateTime lastEditTime;

    /** 是否还在可修改/可追评期限内 */
    private Boolean editable;

    /** 是否还能追评（未追评且仍在期限内） */
    private Boolean canFollowUp;

    /** 追评内容 */
    private String followUp;

    /** 追评晒图，逗号分隔 */
    private String followUpImages;

    /** 追评时间 */
    private LocalDateTime followUpTime;

    private LocalDateTime createTime;

    /** 评价对应的场次时间，列表页展示「2026-12-11 参加」 */
    private LocalDate sessionDate;

    private LocalTime startTime;

    private Integer peopleCount;

    private BigDecimal payAmount;
}
