package com.slrp.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 站内消息实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_notification")
public class Notification extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** SYSTEM 系统通知 / SALE 开售提醒 */
    private String type;

    private String title;

    private String content;

    /** 点击后跳转的前端路由 */
    private String link;

    private Long bizId;

    /** 0 未读 1 已读 */
    private Integer readFlag;

    private LocalDateTime readTime;
}
