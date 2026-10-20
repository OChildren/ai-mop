package com.aimop.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security 配置
 *
 * <p><b>【职责边界】</b>
 * JWT 认证由自己的 JwtAuthFilter 完成，Security 只负责 URL 级权限控制。
 *
 * <p><b>【为什么关闭三项】</b>
 * 前后端分离 + JWT 无状态认证：
 * <ul>
 *   <li>csrf —— token 存 Authorization 头，浏览器不会自动带，CSRF 天然不成立</li>
 *   <li>formLogin —— 不需要登录页，且不关会生成随机密码（留后门账号）</li>
 *   <li>httpBasic —— 不需要弹窗输账号密码</li>
 * </ul>
 *
 * <p><b>【STATELESS 是 JWT 无状态的核心】</b>
 * 不设置的话 Spring 可能创建 HttpSession，与无状态设计冲突。
 */

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        //  因为我们是前后端分离的项目 自己设计了 前端登录页面 后端 jwt 验证 和 登录校验所以关掉 spring security的三项功能
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                //  无状态设置
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(author ->
                        //  分阶段 开发初期允许所有请求
                        author.anyRequest().permitAll()

                );
        return http.build();
    }
}
