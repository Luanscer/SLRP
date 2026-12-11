package com.slrp.venue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 门店新增 / 修改入参。
 */
@Data
public class VenueSaveDTO implements Serializable {

    /** 修改时必填，新增时为空 */
    private Long id;

    @NotNull(message = "所属商家不能为空")
    private Long merchantId;

    @NotBlank(message = "门店名称不能为空")
    private String venueName;

    @NotBlank(message = "详细地址不能为空")
    private String address;

    @NotBlank(message = "城市不能为空")
    private String city;

    private String district;

    private BigDecimal latitude;

    private BigDecimal longitude;

    private String phone;

    private String coverImage;

    private String images;

    private String description;

    private String businessHours;

    private String facilities;

    /** 0 待上架 1 营业中 2 已下线 */
    private Integer status;
}
