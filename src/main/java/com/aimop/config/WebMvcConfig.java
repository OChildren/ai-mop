package com.aimop.config;

import com.aimop.common.util.TraceIdInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC 配置（注册拦截器）
 *
 * <p>【为什么用 WebMvcConfigurer 而不是 WebMvcConfigurationSupport？】
 * <ul>
 *   <li>WebMvcConfigurer 是「增量配置」接口，只覆盖你要改的方法，
 *       其余沿用 Spring Boot 默认配置</li>
 *   <li>WebMvcConfigurationSupport 是全量接管，如果你继承它，
 *       Spring Boot 默认的静态资源映射、消息转换器全没了，要自己重写</li>
 *   <li>所以正确做法是 implements WebMvcConfigurer</li>
 * </ul>
 *
 * <p>【拦截器顺序怎么控制？】
 * 按 addInterceptor 的调用顺序执行，没有 @Order 机制。
 * 所以 addInterceptors 里第一行就是 traceId —— 它必须最先执行，
 * 后面所有切面/日志才能拿到 traceId。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final TraceIdInterceptor traceIdInterceptor;

    public WebMvcConfig(TraceIdInterceptor traceIdInterceptor) {
        this.traceIdInterceptor = traceIdInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(traceIdInterceptor)
                //  所需要拦截的请求 全部请求
                .addPathPatterns("/**")
                //  排除的内容 静态资源 文档路径等
                .excludePathPatterns(
                        "/docs/*",
                        "/doc.html"
                );
    }
}
