package com.aimop.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security 配置
 *
 * <p>当前处于开发阶段：放行 /api/test/** 便于 Postman 联调。
 * 后续接入 JWT 认证后，在这里按接口划分放行规则（登录/注册/文档放行，其余需认证）。
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 前后端分离 + 无状态 token 认证，不需要 CSRF
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/test/**").permitAll()
                        // 其余接口暂放行，等 JWT 体系接入后改为 authenticated()
                        .anyRequest().permitAll()
                );
        return http.build();
    }
}
