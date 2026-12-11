package com.slrp.common.web;

import com.slrp.common.annotation.RequireRole;
import com.slrp.common.context.LoginUser;
import com.slrp.common.context.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

/**
 * 角色鉴权拦截器。
 * <p>读取 {@link RequireRole} 注解（方法优先、其次类），校验当前登录用户角色。
 * 之所以在业务服务里做二次校验：网关只能按路径前缀做粗粒度控制，
 * 无法判断「这个方法允许 MERCHANT 还是 ADMIN」，也无法防止绕过网关直连服务端口。</p>
 */
@Slf4j
public class RoleInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        RequireRole annotation = AnnotatedElementUtils.findMergedAnnotation(
                handlerMethod.getMethod(), RequireRole.class);
        if (annotation == null) {
            annotation = AnnotatedElementUtils.findMergedAnnotation(
                    handlerMethod.getBeanType(), RequireRole.class);
        }
        if (annotation == null) {
            return true;
        }

        LoginUser loginUser = UserContext.get();
        if (loginUser == null || loginUser.getRole() == null) {
            log.warn("未登录访问受限接口 {} {}", request.getMethod(), request.getRequestURI());
            throw new com.slrp.common.exception.BizException(
                    com.slrp.common.result.ResultCode.UNAUTHORIZED);
        }
        boolean allowed = Arrays.asList(annotation.value()).contains(loginUser.getRole());
        if (!allowed) {
            log.warn("越权访问 role={} {} {}", loginUser.getRole(), request.getMethod(), request.getRequestURI());
            throw new com.slrp.common.exception.BizException(
                    com.slrp.common.result.ResultCode.FORBIDDEN);
        }
        return true;
    }
}
