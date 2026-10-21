package com.aimop.security.filter;

import com.aimop.common.result.Result;
import com.aimop.common.result.ResultCode;
import com.aimop.common.util.JwtUtil;
import com.aimop.dto.LoginUser;
import com.aimop.util.UserContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.MDC;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.PathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Slf4j
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;
    private final List<String> whiteList;
    private final PathMatcher pathMatcher = new AntPathMatcher();
    private final StringRedisTemplate stringRedisTemplate;


    public JwtAuthFilter(JwtUtil jwtUtil, ObjectMapper objectMapper, List<String> whiteList, StringRedisTemplate stringRedisTemplate) {
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
        this.whiteList = whiteList;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        log.info("JwtAuthFilter 执行了, uri={}, whiteList={}", request.getRequestURI(), whiteList);
        //  验证路径和token 开始
        //  先从请求中拿出 uri
        String uri = request.getRequestURI();
        //  白名单路径 直接放行
        if (isWhiteList(uri)) {
            filterChain.doFilter(request, response);
            return;
        }
        //  从请求中拿出token
        String token = jwtUtil.resolveToken(request.getHeader("Authorization"));
        if (StringUtils.isEmpty(token)) {
            //  说明token是空的 返回请求需要认证的错误
            log.warn("请求未携带Token | traceId={} | uri={}", MDC.get("traceId"), uri);
            writeError(response, ResultCode.UNAUTHORIZED);
            return;
        }

        //  token成功拿出 开始解析
        Claims claims;
        try {
            claims = jwtUtil.tryParseToken(token);
            //  2026年10月21日14:53:06 现在接入Redis黑名单查询,防止用已经登出的token继续访问业务接口
            String jti = jwtUtil.getJti(claims);
            if (stringRedisTemplate.hasKey("jwt:blacklist:" + jti)){
                writeError(response, ResultCode.ALREADY_LOGOUT);
                return;
            }
        } catch (ExpiredJwtException e) {
            //  token 过期了
            log.warn("Token 已过期 | traceId={} | uri={}", MDC.get("traceId"), uri);
            writeError(response, ResultCode.TOKEN_EXPIRED);
            return;
        } catch (JwtException e) {
            //  可能是格式异常 或者 签名错误
            log.warn("Token 无效 | traceId={} | uri={} | reason={}", MDC.get("traceId"), uri, e.getMessage());
            writeError(response, ResultCode.UNAUTHORIZED);
            return;
        }
        //  这里还需要校验 token 类型,为了防止有人使用 refreshToken 访问业务接口
        if (! jwtUtil.isTokenType(claims, JwtUtil.TYPE_ACCESS)){
            log.warn("Token 类型错误 | traceId={} | uri={} | tokenType = {}",
                    MDC.get("traceId"), uri, jwtUtil.getTokenType(claims));
            writeError(response, ResultCode.UNAUTHORIZED);
            return;
        }

        //  以上流程将Token验证完成 开始存入上下文
        try {
            LoginUser loginUser = new LoginUser(jwtUtil.getUserId(claims), jwtUtil.getUserName(claims), jwtUtil.getNickname(claims));
            UserContext.set(loginUser);
            //  放行执行后续内容
            filterChain.doFilter(request, response);
        } finally {
            //  请求执行完毕之后 要清空用户信息
            UserContext.clean();
        }


    }

    /**
     * 判断路径是否在白名单里
     *
     * <p>【为什么用 AntPathMatcher？】
     * 支持 {@code /**} 通配符，能匹配 {@code /webjars/**} 这类前缀路径。
     * 手写字符串 startsWith 会漏掉各种情况。
     */
    //  提供一个检查是不是白名单的方法
    private boolean isWhiteList(String uri) {
        if (whiteList == null || whiteList.isEmpty()) {
            //  说明 没有配置白名单 自然 uri也不在白名单内
            return false;
        }
        for (String pattern : whiteList) {
            //  pattern 匹配模式 uri 指定路径
            if (pathMatcher.match(pattern, uri)) {
                //  说明在白名单内
                return true;
            }
        }
        return false;
    }

    /**
     * 返回 401 错误响应
     *
     * <p>【为什么要手动写 JSON？】
     * 因为 Filter抛的异常走不到 @RestControllerAdvice（那是DispatcherServlet 触发的）。
     * 只能用 ObjectMapper 手动把 Result 序列化成 JSON。
     *
     * <p>【关键】必须设置 HTTP 状态码 401，
     * 前端的 HTTP 拦截器才能识别出"这是认证失败"而不是普通业务失败。
     */
    //  提供一个手动写异常响应的方法 因为在Filter抛的异常 全局异常捕获是捕捉不到的
    private void writeError(HttpServletResponse response, ResultCode resultCode) throws IOException {
        //  设置为 401 未认证
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        //  保证 响应格式和其他返回的格式一致,这样前端就不用写两套逻辑
        Result<Void> result = Result.fail(resultCode);
        response.getWriter().write(objectMapper.writeValueAsString(result));

    }

}
