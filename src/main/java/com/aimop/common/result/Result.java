package com.aimop.common.result;


import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import org.slf4j.MDC;

import java.io.Serial;
import java.io.Serializable;

/**
 * 统一响应包装
 * <p>
 * 【为什么要包装？】
 * 前端只认一种结构，后端所有分支（成功/业务失败/系统异常）都转成这个结构，
 * 前端就能写一套通用的错误处理逻辑。
 * <p>
 * 【泛型 T 的作用？】
 * 让不同接口返回不同类型的数据，但响应结构一致：
 * Result<User>        data 是 User 对象
 * Result<List<Activity>>  data 是 Activity 数组
 * Result<Void>        data 是 null（Result.ok()）
 */
@Data
public class Result<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 日志追踪Id
     */
    private static final String TRACE_ID_KEY = "traceId";

    /**
     * 业务状态码 0 代表成功
     */
    private Integer code;

    /**
     * 响应提示信息
     */
    private String message;

    /**
     * 业务数据
     */
    private T data;

    /**
     * 日志追踪Id
     */
    private String traceId;

    /**
     * 响应时间戳
     */
    private Long timestamp;

    /**
     * 私有构造器
     */
    private Result(Integer code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.traceId = currentTraceId();
        this.timestamp = System.currentTimeMillis();
    }

    /**
     * 从 MDC（Logging Diagnostic Context，日志上下文）中取 traceId
     * <p>
     * 【MDC 是什么？】
     * Logback 的一个 ThreadLocal Map，存当前线程的日志上下文。
     * 我们在 TraceIdFilter/Interceptor 里往里 put 一个 traceId，
     * 然后 logback 的 pattern 里写 %X{traceId}，
     * 之后所有这个线程打出的日志都会自动带上这个 ID。
     * <p>
     * 【为什么用 MDC 而不是直接 new UUID()？】
     * 因为只有 MDC 能让【日志文件里】也带上 traceId。
     * 如果只在 Result 里 new UUID，日志里没有，排查时就对不上了。
     */
    private String currentTraceId() {
        String traceId = MDC.get(TRACE_ID_KEY);
        return traceId != null ? traceId : java.util.UUID.randomUUID().toString().replace("-", "");
    }

    // =================== 成功情况 ===================

    /**
     * 成功 无业务数据返回
     */
    public static <T> Result<T> success() {
        return new Result<>(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMessage(), null);
    }

    /**
     * 成功 有业务数据返回
     */
    public static <T> Result<T> success(T data) {
        return new Result<>(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMessage(), data);
    }

    /**
     * 失败 使用枚举类内 自带的code和message
     */
    public static <T> Result<T> fail(ResultCode resultCode) {
        return new Result<>(resultCode.getCode(), resultCode.getMessage(), null);
    }

    /**
     * 失败 使用枚举类内 自带的code 和 自定义的message
     */
    public static <T> Result<T> fail(ResultCode resultCode, String message) {
        return new Result<>(resultCode.getCode(), message, null);
    }

    /**
     * 提供自定义的code+message 但最好只有特殊情况使用,否则请严格使用枚举类内的值
     */
    public static <T> Result<T> fail(Integer code, String message) {
        return new Result<>(code, message, null);
    }

    /**
     * 还有一种异常情况是系统异常,系统异常不要将具体异常内容暴露给前端,防止被攻击者利用
     */
    public static <T> Result<T> fail(String detailMessage) {
        return new Result<>(ResultCode.SYSTEM_ERROR.getCode(), ResultCode.SYSTEM_ERROR.getMessage(), null);
    }

    /**
     * 提供一个判断是否成功的接口
     */
    @JsonIgnore
    public boolean isSuccess(){
        return ResultCode.SUCCESS.getCode().equals(this.code);
    }

}
