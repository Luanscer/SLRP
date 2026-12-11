package com.slrp.venue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 项目图集。
 * <p>与 t_activity.images 冗余并存：images 用于列表快速展示，本表用于详情页排序与逐张管理。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_activity_image")
public class ActivityImage extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long activityId;

    private String url;

    private Integer sort;
}
