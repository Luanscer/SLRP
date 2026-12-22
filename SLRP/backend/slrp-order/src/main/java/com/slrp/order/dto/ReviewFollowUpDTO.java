package com.slrp.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 追加评价（追评）请求。
 */
@Data
public class ReviewFollowUpDTO implements Serializable {

    @NotBlank(message = "追评内容不能为空")
    @Size(max = 1000, message = "追评内容最多 1000 字")
    private String content;

    /** 追评晒图 URL，逗号分隔 */
    @Size(max = 1000, message = "追评晒图地址过长，最多 1000 字")
    private String images;
}
