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
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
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
 * 4. <b>令牌版本号校验（即时吊销）</b>——JWT 本身是无状态的，签发后 7 天内都有效；
 * 但账号被停用、用户改密、注销账号、绑定商家身份后，旧令牌必须立刻作废。做法是
 * user-service 在 t_user.token_version 上自增版本号并同步写入 Redis
 * （{@code slrp:auth:ver:{userId}}），本过滤器每次请求比对 JWT 中的 {@code ver} claim
 * 与 Redis 中当前版本号；不一致或缓存不存在都视为未登录（返回 401，前端跳登录）。
 * Redis 不可用时降级为放行，与登录失败锁定服务同一取舍：不能因为缓存故障导致所有人不可用。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    private final SlrpGatewayProperties properties;
    private final ReactiveStringRedisTemplate redisTemplate;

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

        // 跨域预检请求不带 token，必须无条件放行，否则浏览器拿不到 CORS 响应头，
        // 前端所有请求都会在预检阶段失败（表现为 "CORS error"，而非 401）。
        if (HttpMethod.OPTIONS.equals(request.getMethod())) {
            return chain.filter(exchange.mutate().request(stripIdentityHeaders(request)).build());
        }

        boolean whitelisted = isWhitelisted(path);

        if (claims == null) {
            return whitelisted
                    ? chain.filter(exchange.mutate().request(stripIdentityHeaders(request)).build())
                    : reject(exchange, HttpStatus.UNAUTHORIZED, 10002, "请先登录");
        }

        Long userId = parseUserId(claims.getSubject());
        int tokenVersion = parseTokenVersion(claims);

        return isTokenVersionValid(userId, tokenVersion).flatMap(valid -> {
            if (!valid) {
                // 令牌已被吊销（版本号不一致 / 无缓存）：白名单请求按匿名处理，其余直接 401
                return whitelisted
                        ? chain.filter(exchange.mutate().request(stripIdentityHeaders(request)).build())
                        : reject(exchange, HttpStatus.UNAUTHORIZED, 10002, "登录状态已失效，请重新登录");
            }
            return chain.filter(exchange.mutate().request(withIdentityHeaders(request, claims)).build());
        });
    }

    /**
     * 校验 JWT 中的令牌版本号与 Redis 中该用户当前版本号是否一致。
     * 缓存缺失视为失效（fail-closed）：停用/注销的账号可能已没有有效会话，
     * 这样旧令牌即便绕过了版本号自增也能被拒之门外。Redis 本身异常时放行（fail-open）。
     */
    private Mono<Boolean> isTokenVersionValid(Long userId, int tokenVersion) {
        if (userId == null) {
            return Mono.just(false);
        }
        return redisTemplate.opsForValue()
                .get(CommonConstants.AUTH_VERSION_KEY_PREFIX + userId)
                .map(value -> {
                    try {
                        return Integer.parseInt(value) == tokenVersion;
                    } catch (NumberFormatException e) {
                        return false;
                    }
                })
                .defaultIfEmpty(false)
                .onErrorResume(e -> {
                    log.warn("令牌版本号校验失败（Redis 不可用），放行请求 userId={} err={}", userId, e.getMessage());
                    return Mono.just(true);
                });
    }

    private static Long parseUserId(String subject) {
        if (subject == null || subject.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(subject);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 老版本令牌没有 ver claim，按 0 处理（与 token_version 默认值一致） */
    private static int parseTokenVersion(Claims claims) {
        Object ver = claims.get(JwtUtils.CLAIM_TOKEN_VERSION);
        if (ver instanceof Number n) {
            return n.intValue();
        }
        if (ver != null) {
            try {
                return Integer.parseInt(String.valueOf(ver));
            } catch (NumberFormatException ignored) {
                // 非法值按不匹配处理
                return Integer.MIN_VALUE;
            }
        }
        return 0;
    }

    /** 删除所有身份头，防止外部伪造 */
    private static ServerHttpRequest stripIdentityHeaders(ServerHttpRequest request) {
        return request.mutate()
                .headers(h -> {
                    h.remove(CommonConstants.HEADER_USER_ID);
                    h.remove(CommonConstants.HEADER_USER_ROLE);
                    h.remove(CommonConstants.HEADER_USER_NAME);
                    h.remove(CommonConstants.HEADER_USER_MERCHANT_ID);
                })
                .build();
    }

    /** 按 JWT 解析结果重新写入身份头 */
    private static ServerHttpRequest withIdentityHeaders(ServerHttpRequest request, Claims claims) {
        ServerHttpRequest.Builder builder = request.mutate()
                .headers(h -> {
                    h.remove(CommonConstants.HEADER_USER_ID);
                    h.remove(CommonConstants.HEADER_USER_ROLE);
                    h.remove(CommonConstants.HEADER_USER_NAME);
                    h.remove(CommonConstants.HEADER_USER_MERCHANT_ID);
                });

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
        return builder.build();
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
