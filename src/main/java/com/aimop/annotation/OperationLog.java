package com.aimop.annotation;

import java.lang.annotation.*;

/**
 * 自定义一个操作注解
 *
 * <p>【为什么用自定义注解而不是直接写切点表达式】
 * execution("execution(* com.aimop.service..*.audit*(..))")
 * 这种硬编码路径，重构包结构时要同步改切面，容易漏。
 * 用注解表达的是"语义"——只要方法标了它就织入，与包名类名解耦。
 *
 * <p>【为什么要指定 ElementType.METHOD】
 * 只允许标在方法上。因为切点用的是 @annotation()，
 * 标在类上不会被这个切点捕获。
 *
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OperationLog {
    //  定义一些需要用到的属性
    //  模块名称
    String module() default "";
    //  操作描述
    String operation() default "";
    //  是否记录入参
    boolean saveParams() default true;
    //  是否记录返回值
    boolean saveResult() default true;
}
