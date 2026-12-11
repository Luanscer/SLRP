package com.slrp.user.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改个人资料请求。
 */
@Data
public class UpdateProfileDTO {

    @Size(min = 1, max = 50, message = "昵称长度需在 1-50 之间")
    private String username;

    private String avatar;

    @Size(max = 50, message = "姓名过长")
    private String realName;

    /** 0 未知 1 男 2 女 */
    private Integer gender;

    /** yyyy-MM-dd */
    private String birthday;
}
