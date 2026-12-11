package com.slrp.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 浏览足迹实体。同一用户对同一项目只保留一条，重复浏览更新 browse_time。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_browse_history")
public class BrowseHistory extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long activityId;

    private Long venueId;

    private LocalDateTime browseTime;
}
