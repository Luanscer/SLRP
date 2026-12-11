package com.slrp.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记接口为公开访问（无需登录态）。
 * <p>目前仅用于生成接口清单与文档说明；真正的白名单由网关的
 * {@code whitelist} 配置维护。两者保持一致即可。</p>
 */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface PublicApi {
}
