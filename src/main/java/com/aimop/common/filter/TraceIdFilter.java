package com.aimop.common.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * 发现当使用GET方式请求POST方法时,控制台输出的traceId为null,说明并没有执行之前的MDC.put
 * 即 请求方法不匹配异常(HttpRequestMethodNotSupportedException) 是在 DispatcherServlet 时候抛出的
 * 并未执行到 Interceptor 所以 MDC.put 并未执行
 * <p>
 * 所以现在将 MDC.put 和 MDC.remove 放到 Filter 中执行
 */
public class TraceIdFilter extends OncePerRequestFilter {

    private static final String TRACE_ID = "traceId";
    private static final String HEADER_NAME = "X-Trace-Id";


    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        //  先从请求中拿出 是否带有 traceId, 保证整个业务流程使用同一个 traceId
        String traceId = request.getHeader(HEADER_NAME);

        //  判断是否为空
        if (traceId == null || traceId.isBlank()) {
            //  为空 随机取一个 值
            traceId = UUID.randomUUID().toString().replace("-", "");
        }
        MDC.put(TRACE_ID, traceId);

        //  这里建议是将 traceId 回写到响应头中, 方便下游 或 后续业务继续使用 traceId
        response.setHeader(HEADER_NAME, traceId);

        try {
            //  执行后续
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(TRACE_ID);
        }
    }
}
