package com.aimop.aspect;

import com.aimop.annotation.OperationLog;
import com.aimop.entity.OperLog;
import com.aimop.service.OperLogService;
import com.aimop.util.UserContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.List;


/**
 * 操作日志 切面
 */
@Slf4j
@Aspect
@Component
public class OperLogAspect {

    private static final int MAX_TEXT_LENGTH = 1000;      // 文本最大长度

    @Resource
    private OperLogService operLogService;

    @Resource
    private ObjectMapper objectMapper;

    /**
     * 启用环绕通知,即在加了@OperationLog进行插入
     */
    @Around("@annotation(operationLog)")
    public Object around(ProceedingJoinPoint pjp, OperationLog operationLog) throws Throwable {
        //  准备记录操作时间
        long start = System.currentTimeMillis();
        Object result = null;
        Throwable error = null;
        try {
            //  执行加了注释的方法
            result = pjp.proceed();
            return result;
        } catch (Throwable e) {
            error = e;
            throw e;
        } finally {
            try {
                //  写业务日志
                record(pjp, operationLog, result, error, System.currentTimeMillis() - start);
            } catch (Exception e) {
                //  写业务日志失败的话 只记录日志 不能影响业务
                log.error("操作日志记录失败 | traceId={} | errorMessage={}", MDC.get("traceId"), e.getMessage(), e);
            }
        }
    }

    /**
     * 组装写入操作日志
     */
    private void record(ProceedingJoinPoint pjp, OperationLog operationLog, Object result, Throwable error, long cost) {
        //  日志实体
        OperLog operLog = new OperLog();
        //  操作人信息
        operLog.setUserId(UserContext.getUserId());
        operLog.setUsername(UserContext.getUserName());
        //  操作模块与操作描述
        operLog.setModule(operationLog.module());
        operLog.setOperation(operationLog.operation());
        //  方法签名
        MethodSignature signature = (MethodSignature) pjp.getSignature();
        operLog.setMethod(signature.getDeclaringTypeName() + "." + signature.getName() + "()");
        //  入参
        if (operationLog.saveParams()) {
            operLog.setParams(serializeArgs(pjp.getArgs()));
        }
        //  返回结果
        if (error == null && operationLog.saveResult()) {
            operLog.setResult(truncate(toJson(result), MAX_TEXT_LENGTH));
        }
        //  ip地址
        operLog.setIp(getClientIp());
        //  耗时
        operLog.setCostTime(cost);
        //  请求是否成功
        operLog.setSuccess(error == null ? 1 : 0);
        if (error != null) {
            //  把错误信息写进去
            operLog.setErrorMsg(truncate(error.getMessage(), MAX_TEXT_LENGTH));
        }
        operLogService.save(operLog);

    }

    /**
     * 获取客户端Ip
     */
    private String getClientIp() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return null;
        }
        HttpServletRequest request = attributes.getRequest();
        String ip = request.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isBlank() && !"unknown".equalsIgnoreCase(ip)) {
            // X-Forwarded-For 可能是 "client, proxy1, proxy2"，第一个才是真实客户端
            int idx = ip.indexOf(',');
            return idx > 0 ? ip.substring(0, idx).trim() : ip.trim();
        }
        ip = request.getHeader("Proxy-Client-IP");
        if (ip != null && !ip.isBlank() && !"unknown".equalsIgnoreCase(ip)) {
            return ip;
        }
        ip = request.getHeader("WL-Proxy-Client-IP");
        if (ip != null && !ip.isBlank() && !"unknown".equalsIgnoreCase(ip)) {
            return ip;
        }
        return request.getRemoteAddr();
    }

    /**
     * 序列化入参
     * <p>【为什么要过滤 HttpServletRequest / MultipartFile】
     * 这些对象序列化会抛异常（流已经消费、无法读取内部状态），
     * 必须先过滤掉。
     */
    private String serializeArgs(Object[] args) {
        if (args == null || args.length == 0) {
            return null;
        }
        List<Object> serializable = Arrays.stream(args).filter(arg -> !(arg instanceof HttpServletRequest)).filter(arg -> !(arg instanceof jakarta.servlet.http.HttpServletResponse)).filter(arg -> !(arg instanceof MultipartFile)).filter(arg -> !(arg instanceof org.springframework.validation.BindingResult)).toList();
        return truncate(toJson(serializable), MAX_TEXT_LENGTH);
    }

    /**
     * 对转换后的文本进行截取
     */
    private String truncate(String text, int maxLength) {
        if (text == null) {
            return null;
        }
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...(truncated)";
    }

    /**
     * 转 JSON，任何异常都吞掉（不能影响业务）
     */
    private String toJson(Object obj) {
        if (obj == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[序列化失败: " + e.getMessage() + "]";
        }
    }
}
