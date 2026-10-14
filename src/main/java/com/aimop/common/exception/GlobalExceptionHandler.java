package com.aimop.common.exception;

import com.aimop.common.result.Result;
import com.aimop.common.result.ResultCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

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
 * @ExceptionHandler(Exception.class) 优先级最低，放最后不影响其他处理器。
 * 顺序上"看起来"无关，实际执行是按类型匹配的，写在前面也不冲突。
 */
@Slf4j
//  @ControllerAdvice + @ResponseBody
@RestControllerAdvice
public class GlobalExceptionHandler {


    //  业务异常
    @ExceptionHandler(BizException.class)
    public Result<Void> handleBizException(BizException e, HttpServletRequest request){
        log.warn("业务异常 | traceId={} | uri={} | code={} | msg={}",
                MDC.get("traceId"), request.getRequestURI(),
                e.getResultCode().getCode(), e.getMessage());
        return Result.fail(e.getResultCode());
    }

    // 参数校验异常
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidException(MethodArgumentNotValidException e){
        List<FieldError> fieldErrors = e.getBindingResult().getFieldErrors();
        String message = fieldErrors.stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));

        log.warn("参数校验失败 | traceId={} | msg={}",
                MDC.get("traceId"), message);
        return Result.fail(ResultCode.PARAM_INVALID, message);
    }
}
