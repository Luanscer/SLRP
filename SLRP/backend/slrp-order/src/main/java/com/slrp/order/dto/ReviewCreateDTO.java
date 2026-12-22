package com.slrp.order.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 提交评价请求。
 */
@Data
public class ReviewCreateDTO implements Serializable {

    @NotNull(message = "订单不能为空")
    private Long orderId;

    @NotNull(message = "评分不能为空")
    @Min(value = 1, message = "评分最低 1 分")
    @Max(value = 5, message = "评分最高 5 分")
    private Integer rating;

    @NotBlank(message = "评价内容不能为空")
    @Size(max = 1000, message = "评价内容最多 1000 字")
    private String content;

    /** 晒图 URL，逗号分隔 */
    @Size(max = 1000, message = "晒图地址过长，最多 1000 字")
    private String images;

    private Boolean anonymous;
}
