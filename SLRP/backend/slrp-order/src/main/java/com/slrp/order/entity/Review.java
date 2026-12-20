package com.slrp.order.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 评价。一个订单只能评价一次（uk_order_id 保证）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_review")
public class Review extends BaseEntity {

    private Long id;

    private Long orderId;

    private String orderNo;

    private Long userId;

    private String userNickname;

    private String userAvatar;

    private Long venueId;

    private Long activityId;

    /** 1-5 */
    private Integer rating;

    private String content;

    private String images;

    private Integer anonymous;

    private String reply;

    private LocalDateTime replyTime;

    /** 0 隐藏 1 显示 */
    private Integer status;

    /** 修改次数（最多 3 次） */
    private Integer editCount;

    /** 最近修改时间 */
    private LocalDateTime lastEditTime;

    /** 追评内容（每条评价最多追加一次） */
    private String followUp;

    /** 追评晒图，逗号分隔 */
    private String followUpImages;

    /** 追评时间 */
    private LocalDateTime followUpTime;
}
