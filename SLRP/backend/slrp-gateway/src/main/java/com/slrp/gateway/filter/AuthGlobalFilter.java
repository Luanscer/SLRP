package com.slrp.gateway.filter;

import com.slrp.common.constant.CommonConstants;
import com.slrp.common.util.JwtUtils;
import com.slrp.gateway.config.SlrpGatewayProperties;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 网关统一鉴权过滤器
 * <p>
 * 设计要点：
 * 1. <b>网关是唯一鉴权入口</b>——JWT 只在这里解析一次，解析结果以请求头的形式透传给业务服务，
 * 业务服务用拦截器读头即可，避免每个服务都写一遍 token 解析逻辑（也避免各处密钥不一致）。
 * 2. <b>先剥离再注入</b>——外部请求可能自己伪造 X-User-Id 头，所以无论是白名单请求还是鉴权通过
 * 的请求，都必须先把这些头删掉再按解析结果重新写入，否则用户可以直接以管理员身份调接口。
 * 3. <b>白名单走"剥离但放行"</b>——登录、注册、商品浏览这类接口不需要登录，但如果用户已登录，
 * 业务层仍需要知道他是谁（比如详情页要显示"已收藏"），所以这里仍然解析 token 并注入头，
 * 只是解析失败时不拦截。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    private final SlrpGatewayProperties properties;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // 内部服务间调用接口一律不允许从外网访问。
        // 注意要判 contains 而不是 startsWith：网关路径带 /api/user 这类前缀，
        // 真正的内部路径是 StripPrefix 之后的 /inner/user/xxx，只有判 contains 才拦得住。
        if (path.startsWith("/inner/") || path.contains("/inner/")) {
            return reject(exchange, HttpStatus.FORBIDDEN, 10003, "内部接口不对外开放");
        }

        String token = JwtUtils.stripPrefix(request.getHeaders().getFirst(CommonConstants.HEADER_TOKEN));
        Claims claims = token == null ? null : JwtUtils.parse(properties.getJwt().getSecret(), token);

        // 无论是否白名单，都先构造一个干净请求：删除所有身份头，防止外部伪造
        ServerHttpRequest.Builder builder = request.mutate()
                .headers(h -> {
                    h.remove(CommonConstants.HEADER_USER_ID);
                    h.remove(CommonConstants.HEADER_USER_ROLE);
                    h.remove(CommonConstants.HEADER_USER_NAME);
                    h.remove(CommonConstants.HEADER_USER_MERCHANT_ID);
                });

        if (claims != null) {
            String userId = claims.getSubject();
            String role = claims.get(JwtUtils.CLAIM_ROLE, String.class);
            String username = claims.get(JwtUtils.CLAIM_USERNAME, String.class);
            Object merchantId = claims.get(JwtUtils.CLAIM_MERCHANT_ID);

            builder.header(CommonConstants.HEADER_USER_ID, userId == null ? "" : userId);
            builder.header(CommonConstants.HEADER_USER_ROLE, role == null ? CommonConstants.ROLE_USER : role);
            if (username != null) {
                // 中文昵称走 HTTP 头需要 URL 编码，否则 Tomcat 按 ISO-8859-1 解码会乱码
                builder.header(CommonConstants.HEADER_USER_NAME,
                        java.net.URLEncoder.encode(username, StandardCharsets.UTF_8));
            }
            if (merchantId != null) {
                // claims 里的数字可能被反序列化成 Integer/Long，统一按整数值转字符串
                String mid = merchantId instanceof Number n
                        ? String.valueOf(n.longValue())
                        : String.valueOf(merchantId);
                builder.header(CommonConstants.HEADER_USER_MERCHANT_ID, mid);
            }
        }

        boolean whitelisted = isWhitelisted(path);
        // 跨域预检请求不带 token，必须无条件放行，否则浏览器拿不到 CORS 响应头，
        // 前端所有请求都会在预检阶段失败（表现为 "CORS error"，而非 401）。
        if (org.springframework.http.HttpMethod.OPTIONS.equals(request.getMethod())) {
            return chain.filter(exchange.mutate().request(builder.build()).build());
        }
        if (!whitelisted && claims == null) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, 10002, "请先登录");
        }

        return chain.filter(exchange.mutate().request(builder.build()).build());
    }

    private boolean isWhitelisted(String path) {
        List<String> whitelist = properties.getWhitelist();
        if (whitelist == null || whitelist.isEmpty()) {
            return false;
        }
        for (String pattern : whitelist) {
            if (MATCHER.match(pattern, path)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 直接在网关返回统一结构的 JSON。注意这里不能抛异常交给全局异常处理器——
     * WebFlux 下的异常处理链路与 MVC 不同，且网关层的错误不该依赖业务服务的 @RestControllerAdvice。
     */
    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status, int code, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = String.format("{\"code\":%d,\"message\":\"%s\",\"data\":null,\"success\":false}", code, message);
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        // 必须早于路由转发，数值越小越先执行
        return -100;
    }
}
