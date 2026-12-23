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

    @Size(max = 255, message = "头像地址最多 255 字")
    private String avatar;

    @Size(max = 50, message = "姓名过长")
    private String realName;

    /** 0 未知 1 男 2 女 */
    private Integer gender;

    /** yyyy-MM-dd */
    @Pattern(regexp = "^$|^\\d{4}-\\d{2}-\\d{2}$", message = "生日格式不正确，应为 yyyy-MM-dd")
    private String birthday;
}
