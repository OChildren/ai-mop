package com.aimop;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * AI-MOP 智能营销运营平台
 *
 * <p>【面试要点】启动类上的四个注解分别是什么？
 * <ul>
 *   <li>{@code @SpringBootApplication} = {@code @SpringBootConfiguration}
 *       + {@code @EnableAutoConfiguration} + {@code @ComponentScan}</li>
 *   <li>{@code @EnableTransactionManagement} 开启声明式事务。
 *       SpringBoot 已通过 {@code TransactionAutoConfiguration} 自动开启，
 *       这里显式写出是为了表达明确，也方便面试讲解</li>
 *   <li>{@code @EnableScheduling} 开启定时任务。
 *       后续阶段用于：缓存预热、向量库增量同步、活动状态自动流转</li>
 *   <li>{@code @MapperScan} 让 MyBatis 扫描 Mapper 接口并注册为 Bean，
 *       省去每个接口都加 {@code @Mapper} 的麻烦</li>
 * </ul>
 *
 * <p>【面试追问】{@code @SpringBootApplication} 为什么等同于三个注解？
 * <pre>
 *   @SpringBootConfiguration  → 标记这是配置类（本质是 @Configuration）
 *   @EnableAutoConfiguration   → 开启自动装配，核心是读取
 *                               META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
 *                               按条件装配 Bean，这是 Spring Boot 不需要写 XML 的根本原因
 *   @ComponentScan            → 扫描当前包及子包下的 @Component/@Service/@Controller
 * </pre>
 */
@SpringBootApplication
@EnableTransactionManagement
@EnableScheduling
@MapperScan("com.aimop.mapper")
public class AIMopApplication {

    public static void main(String[] args) {
        SpringApplication.run(AIMopApplication.class, args);
        System.out.println("""

                ================================================
                  AI-MOP 智能营销运营平台启动成功
                  接口文档: http://localhost:8080/doc.html
                ================================================
                """);
    }
}
