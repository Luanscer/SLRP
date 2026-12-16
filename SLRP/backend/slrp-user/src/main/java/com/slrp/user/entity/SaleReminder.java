package com.slrp.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 开售提醒订阅：用户 + 项目 + 日期 维度。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_sale_reminder")
public class SaleReminder extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long activityId;

    /** 要提醒的日期（该日期的场次开始可订时提醒） */
    private LocalDate remindDate;

    /** 0 未发送 1 已发送 */
    private Integer notified;

    private LocalDateTime notifyTime;
}
