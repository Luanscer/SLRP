package com.slrp.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 角色校验注解，可标注在类或方法上。
 * <p>方法上的注解优先于类上的注解。由 {@code RoleInterceptor} 统一拦截。
 * 网关已完成 JWT 校验并透传角色，这里做服务内的二次防护，
 * 避免绕过网关直接访问业务端口时越权。</p>
 */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {

    /** 允许访问的角色，满足其一即可 */
    String[] value();
}
