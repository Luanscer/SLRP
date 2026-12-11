package com.slrp.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 用户表实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_user")
public class User extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 手机号（登录账号） */
    private String phone;

    /** BCrypt 散列后的密码，序列化为 JSON 时忽略 */
    @JsonIgnore
    private String password;

    private String username;

    private String avatar;

    private String realName;

    /** 0 未知 1 男 2 女 */
    private Integer gender;

    private LocalDate birthday;

    /** USER / MERCHANT / ADMIN */
    private String role;

    private Long merchantId;

    /** 0 禁用 1 正常 */
    private Integer status;

    private LocalDateTime lastLogin;
}
