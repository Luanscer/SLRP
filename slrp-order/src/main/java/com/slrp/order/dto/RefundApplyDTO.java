package com.slrp.order.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 申请退款请求。
 */
@Data
public class RefundApplyDTO implements Serializable {

    @NotBlank(message = "退款原因不能为空")
    private String reason;
}
