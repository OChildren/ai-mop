package com.aimop.config;


import com.aimop.common.filter.TraceIdFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

@Configuration
public class FilterConfig {

    /**
     * 将过滤器注册
     */
    @Bean
    public FilterRegistrationBean<TraceIdFilter> traceIdFilterRegistration(){
        FilterRegistrationBean<TraceIdFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new TraceIdFilter());
        //  设置需要过滤的地址
        registration.addUrlPatterns("/*");
        registration.setName("traceIdFilter");
        //  将这个过滤器 设置成 最高优先级的
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
