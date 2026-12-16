package com.slrp.user.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内消息展示对象。
 */
@Data
public class NotificationVO {

    private Long id;

    /** SYSTEM 系统通知 / SALE 开售提醒 */
    private String type;

    private String title;

    private String content;

    private String link;

    private Long bizId;

    private Integer readFlag;

    private LocalDateTime readTime;

    private LocalDateTime createTime;
}
