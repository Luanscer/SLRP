package com.slrp.venue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 门店。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_venue")
public class Venue extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long merchantId;

    private String venueName;

    private String address;

    private String city;

    private String district;

    /** 纬度，用于 Haversine 距离计算 */
    private BigDecimal latitude;

    /** 经度 */
    private BigDecimal longitude;

    private String phone;

    private String coverImage;

    /** 门店图集，逗号分隔 */
    private String images;

    private String description;

    /** 营业时间，如 10:00-22:00 */
    private String businessHours;

    /** 设施标签，逗号分隔，如 免费停车,WiFi,包间 */
    private String facilities;

    private BigDecimal rating;

    private Integer reviewCount;

    private Integer orderCount;

    /** 0 待上架 1 营业中 2 已下线 */
    private Integer status;
}
