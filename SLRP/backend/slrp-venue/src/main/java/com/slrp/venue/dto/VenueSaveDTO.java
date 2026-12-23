package com.slrp.venue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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

    /** 管理员代运营时可指定；普通商家会被登录上下文覆盖，前端无需传，因此不做非空校验 */
    private Long merchantId;

    @NotBlank(message = "门店名称不能为空")
    @Size(max = 100, message = "门店名称最多 100 字")
    private String venueName;

    @NotBlank(message = "详细地址不能为空")
    @Size(max = 255, message = "详细地址最多 255 字")
    private String address;

    @NotBlank(message = "城市不能为空")
    @Size(max = 50, message = "城市最多 50 字")
    private String city;

    @Size(max = 50, message = "区县最多 50 字")
    private String district;

    private BigDecimal latitude;

    private BigDecimal longitude;

    @Size(max = 20, message = "门店电话最多 20 字")
    private String phone;

    @Size(max = 255, message = "封面图地址最多 255 字")
    private String coverImage;

    @Size(max = 1000, message = "门店图集地址过长，最多 1000 字")
    private String images;

    private String description;

    @Size(max = 100, message = "营业时间最多 100 字")
    private String businessHours;

    @Size(max = 500, message = "设施标签最多 500 字")
    private String facilities;

    /** 0 待上架 1 营业中 2 已下线 */
    private Integer status;
}
