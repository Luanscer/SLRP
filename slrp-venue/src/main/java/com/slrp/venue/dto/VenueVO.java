package com.slrp.venue.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 门店视图对象。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VenueVO implements Serializable {

    private Long id;

    private Long merchantId;

    private String merchantName;

    private String venueName;

    private String address;

    private String city;

    private String district;

    private BigDecimal latitude;

    private BigDecimal longitude;

    private String phone;

    private String coverImage;

    private List<String> images;

    private String description;

    private String businessHours;

    private List<String> facilities;

    private BigDecimal rating;

    private Integer reviewCount;

    private Integer orderCount;

    private Integer status;

    /** 距离（km），仅在传入了用户坐标时计算 */
    private Double distanceKm;

    /** 格式化距离，如「1.2km」 */
    private String distanceText;

    /** 该门店在售项目数 */
    private Integer activityCount;
}
