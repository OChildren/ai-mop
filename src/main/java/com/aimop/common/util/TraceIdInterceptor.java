package com.aimop.common.util;


import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.UUID;

/**
 * 链路追踪拦截器
 *
 * <p>【作用】在请求入口生成 traceId 放进 MDC，
 * 让本次请求打出的所有日志都自动带上这个 ID，最后由 Result 返回给前端。
 *
 * <p>【为什么用 Interceptor 而不是 Filter？】
 * <ul>
 *   <li>Filter 在 DispatcherServlet 之前执行，属于 Servlet 规范，能拿到原始 HttpServletRequest</li>
 *   <li>Interceptor 在 Controller 前后执行，属于 Spring MVC，能直接拿到 HandlerMethod</li>
 *   <li>本场景只关心"给请求打个标记"，两者都能做。但 Interceptor 能同时拿到方法签名，
 *       后面做「操作日志切面」时两者可以配合：Interceptor 管 traceId，AOP 管谁调用了什么</li>
 *   <li>JWT 认证更适合用 Filter —— 因为需要在 Spring MVC 之前就拦掉非法请求，
 *       避免进入业务逻辑</li>
 * </ul>
 *
 * <p>【为什么清理要写在 afterCompletion 而不是 postHandle？】
 * <ul>
 *   <li>postHandle 在视图渲染完成后执行，但<b>handler 抛异常时不会执行</b></li>
 *   <li>afterCompletion 在请求彻底结束后执行，<b>无论成功失败都会执行</b></li>
 *   <li>如果写在 postHandle，异常场景下 traceId 残留，线程复用会导致日志串号</li>
 * </ul>
 */
@Component
public class TraceIdInterceptor implements HandlerInterceptor {

    /**
     * MDC 中 traceId 的 key，必须与 logback 配置里的 %X{traceId} 和 Result 里的 TRACE_ID_KEY 一致
     */
    public static final String TRACE_ID = "traceId";

    /**
     * 上游传递 traceId 的请求头名
     */
    private static final String HEADER_NAME = "X-Trace-Id";


    /**
     * 请求进入时调用，返回 true 放行
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String traceId = request.getHeader(HEADER_NAME);

        if (traceId == null || traceId.isBlank()) {
            //  前端 或 上游 传入的请求头中 没有日志追踪 ID
            traceId = UUID.randomUUID().toString().replace("-", "");
        }
        MDC.put(TRACE_ID, traceId);
        return true;
    }

    /**
     * 请求结束后要清理MDC日志内容
     * 必须 remove，否则 Tomcat 线程池复用线程时会导致日志串号
     */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, @Nullable Exception ex) throws Exception {
        MDC.remove(TRACE_ID);
    }
}
