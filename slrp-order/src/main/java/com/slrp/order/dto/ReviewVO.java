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

    private LocalDateTime createTime;

    /** 评价对应的场次时间，列表页展示「2026-12-11 参加」 */
    private LocalDate sessionDate;

    private LocalTime startTime;

    private Integer peopleCount;

    private BigDecimal payAmount;
}
