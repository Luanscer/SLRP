package com.slrp.order.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 创建订单请求。
 * <p>客户端只传「约哪个场次、几个人、谁的联系方式、用哪张券」，
 * 价格、库存、门店信息全部由服务端按场次快照计算，绝不信任前端传来的金额。</p>
 */
@Data
public class OrderCreateDTO implements Serializable {

    @NotNull(message = "场次不能为空")
    private Long sessionId;

    @NotNull(message = "预约人数不能为空")
    @Min(value = 1, message = "至少预约 1 人")
    @Max(value = 20, message = "单笔最多预约 20 人")
    private Integer peopleCount;

    @NotBlank(message = "联系人不能为空")
    @Size(max = 50, message = "联系人最多 50 字")
    private String contactName;

    @NotBlank(message = "联系电话不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String contactPhone;

    /** 用户券 ID，可为空 */
    private Long userCouponId;

    @Size(max = 255, message = "备注最多 255 字")
    private String remark;

    /** 是否参与拼场（当项目设置了最低成团人数时才有效） */
    private Boolean joinGroup;
}
