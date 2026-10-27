package com.aimop.common.exception;

import com.aimop.common.result.Result;
import com.aimop.common.result.ResultCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.util.List;
import java.util.stream.Collectors;


/**
 * 全局异常处理器
 *
 * <p>【为什么用 @RestControllerAdvice 而不是 @ControllerAdvice？】
 * = @ControllerAdvice + @ResponseBody
 * 保证方法返回值（Result 对象）被序列化成 JSON，而不是当成视图名去找模板。
 *
 * <p>【为什么要分异常类型处理？】
 * 业务异常和系统异常的处理策略完全不同：
 * <table border="1">
 *   <tr><th>维度</th><th>业务异常</th><th>系统异常</th></tr>
 *   <tr><td>返回前端</td><td>具体 message</td><td>统一"系统繁忙"</td></tr>
 *   <tr><td>日志级别</td><td>warn</td><td>error + 堆栈</td></tr>
 *   <tr><td>是否告警</td><td>否</td><td>是</td></tr>
 * </table>
 *
 * <p>【为什么兜底的 Exception handler 要放最后？】
 * Spring 按异常类型做精确匹配，能找到更具体的就用更具体的。
 *
 * @ExceptionHandler(Exception.class) 优先级最低，放最后不影响其他处理器。
 * 顺序上"看起来"无关，实际执行是按类型匹配的，写在前面也不冲突。
 */
//  @ControllerAdvice + @ResponseBody
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {


    /**
     * 业务异常
     */

    @ExceptionHandler(BizException.class)
    public Result<Void> handleBizException(BizException e, HttpServletRequest request) {
        log.warn("业务异常 | traceId={} | uri={} | code={} | msg={}",
                MDC.get("traceId"), request.getRequestURI(),
                e.getResultCode().getCode(), e.getMessage());
        return Result.fail(e.getResultCode());
    }

    /**
     * 参数校验异常
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidException(MethodArgumentNotValidException e) {
        List<FieldError> fieldErrors = e.getBindingResult().getFieldErrors();
        String message = fieldErrors.stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));

        log.warn("参数校验失败 | traceId={} | msg={}",
                MDC.get("traceId"), message);
        return Result.fail(ResultCode.PARAM_INVALID, message);
    }

    /**
     * 参数绑定异常
     */
    @ExceptionHandler(BindException.class)
    public Result<Void> handleBindException(BindException e) {
        //  从异常信息中取出异常内容
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage).collect(Collectors.joining("; "));
        log.warn("参数绑定失败 | traceId={} | msg={}",
                MDC.get("traceId"), message);
        return Result.fail(ResultCode.PARAM_INVALID, message);
    }

    /**
     * 请求参数不匹配异常
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        String message = "参数类型错误：" + e.getName() + " 期望 "
                + (e.getRequiredType() == null ? "未知" : e.getRequiredType().getSimpleName());
        log.warn("参数类型错误 | traceId={} | param={}",
                MDC.get("traceId"), e.getName());
        return Result.fail(ResultCode.PARAM_INVALID, message);
    }

    /**
     * 请求体格式异常 JSON 格式异常
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("请求体格式异常 | traceId={}", MDC.get("traceId"),e);
        return Result.fail(ResultCode.PARAM_INVALID, "请求体格式错误, 请检查 JSON 格式");
    }


    /**
     * 请求方式不匹配 post类型使用了 get请求
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Result<Void> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.warn("请求方式不支持 | traceId={} | method = {}", MDC.get("traceId"), e.getMethod());
        return Result.fail(ResultCode.PARAM_INVALID,
                "不支持 " + e.getMethod() +
                        " 请求，请使用 " + String.join("/",
                        e.getSupportedMethods() == null ?
                                new String[]{"正确方法"}
                                : e.getSupportedMethods()));
    }


    /**
     * 请求地址不存在异常
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public Result<Void> handleNotFound(NoHandlerFoundException e){
        log.warn("接口不存在 | traceId={} | uri={}",MDC.get("traceId"),e.getRequestURL());
        return Result.fail(ResultCode.PARAM_INVALID, "接口不存在: " + e.getRequestURL());
    }

    /**
     * 主键冲突异常
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicateKey(DuplicateKeyException e){
        log.warn("唯一约束冲突异常 | traceId={} | msg={}",MDC.get("traceId"),e.getMessage());
        return Result.fail(ResultCode.PARAM_INVALID, "数据已存在, 请勿重复提交");
    }

    /**
     * 缺少请求参数异常
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParam(MissingServletRequestParameterException e){
        String message = "缺少必要参数: " + e.getParameterName();
        log.warn("缺少请求参数 | traceId={} | param={} ",
                MDC.get("traceId"), e.getParameterName());
        return Result.fail(ResultCode.PARAM_INVALID, message);
    }

    /**
     * 想不起来还有啥具体的异常了,最后做一种兜底的异常 系统异常
     * 当有异常没有被以上异常捕获机制捕获,就靠这最后一种异常兜底
     * 该异常需要打印详细的堆栈信息,需要精准定位,但不能将异常详细内容全部暴露给前端
     * 而且该异常需要达到error级别
     *
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Result<Void> handleException(Exception e, HttpServletRequest request){
        log.error("系统异常 | traceId={} | uri={} | message={}"
        , MDC.get("traceId"), request.getRequestURI(), e.getMessage(), e);
        return Result.fail(e.getMessage());
    }
}
