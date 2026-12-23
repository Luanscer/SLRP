package com.slrp.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 申请退款请求。
 */
@Data
public class RefundApplyDTO implements Serializable {

    @NotBlank(message = "退款原因不能为空")
    @Size(max = 255, message = "退款原因最多 255 字")
    private String reason;
}
