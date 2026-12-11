package com.slrp.venue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 品类字典。
 * <p>剧本杀 / 密室逃脱 / 桌游 / 手作陶艺 / 烘焙 / 射箭 等，支持二级分类。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_category")
public class Category extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String icon;

    /** 父品类，0 为顶级 */
    private Long parentId;

    /** 排序值，越小越前 */
    private Integer sort;

    /** 0 停用 1 启用 */
    private Integer status;
}
