package com.aimop.config;


import com.aimop.common.filter.TraceIdFilter;
import com.aimop.common.util.JwtUtil;
import com.aimop.security.filter.JwtAuthFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;

@Configuration
public class FilterConfig {

    /**
     * 将过滤器注册 traceId的过滤器
     */
    @Bean
    public FilterRegistrationBean<TraceIdFilter> traceIdFilterRegistration() {
        FilterRegistrationBean<TraceIdFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new TraceIdFilter());
        //  设置需要过滤的地址
        registration.addUrlPatterns("/*");
        registration.setName("traceIdFilter");
        //  将这个过滤器 设置成 最高优先级的
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    /**
     * 注册Jwt过滤器
     */
    @Bean
    public FilterRegistrationBean<JwtAuthFilter> jwtAuthFilterRegistration(
            JwtUtil jwtUtil,
            ObjectMapper objectMapper,
            @Value("${jwt.white-list}") List<String> whiteList,
            StringRedisTemplate stringRedisTemplate
    ) {

        FilterRegistrationBean<JwtAuthFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new JwtAuthFilter(jwtUtil, objectMapper, whiteList, stringRedisTemplate));
        //  所有接口都得走
        registration.addUrlPatterns("/*");
        registration.setName("jwtAuthFilter");
        //  在traceId后执行,因为其中会用到traceId进行日志打印
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;

    }
}
