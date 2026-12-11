package com.slrp.venue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalTime;

/**
 * 场次周模板。
 * <p>商家不想每天手排，于是按「每周几 + 时段」配置模板，
 * 再由排期任务批量生成未来 N 天的场次。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_session_template")
public class SessionTemplate extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long activityId;

    private Long venueId;

    /** 星期几 1-7（1=周一） */
    private Integer dayOfWeek;

    private LocalTime startTime;

    private LocalTime endTime;

    private Integer totalSeats;

    private BigDecimal price;

    private Integer minGroupSize;

    /** 0 停用 1 启用 */
    private Integer status;
}
