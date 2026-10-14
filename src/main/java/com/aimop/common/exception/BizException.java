package com.aimop.common.exception;

import com.aimop.common.result.ResultCode;
import lombok.Getter;

import java.io.Serial;

/**
 * 自定义业务异常
 *
 * <p>【定位】表示"可预期的业务规则失败"，比如：
 * <ul>
 *   <li>活动不存在（前端传的 id 有问题）</li>
 *   <li>优惠券已抢光（库存不足）</li>
 *   <li>用户已领取过该券（重复请求）</li>
 *   <li>审批状态不允许此操作（流程冲突）</li>
 * </ul>
 *
 * <p>【为什么要自定义，而不是直接用 RuntimeException？】
 * <ul>
 *   <li>能携带 ResultCode，让全局异常处理器直接拿到结构化的错误码，
 *       而不是从异常 message 里解析字符串</li>
 *   <li>能区分「业务异常」和「系统异常」：
 *       业务异常返回友好提示 + warn 日志，系统异常收敛为 SYSTEM_ERROR + error 日志</li>
 *   <li>让调用方语义清晰：throw new BizException(ResultCode.COUPON_SOLD_OUT)
 *       一眼就知道是业务规则校验失败</li>
 * </ul>
 *
 * <p>【为什么继承 RuntimeException 而不是 Exception？】⚠️ 重点
 * <ul>
 *   <li>受检异常（Exception 非 RuntimeException 子类）会强制要求 catch 或 throws</li>
 *   <li>业务代码层层调用时，方法签名要一路加 throws，业务逻辑被污染</li>
 *   <li>"抛业务异常"本身就是一种提示，强制 catch 反而是累赘</li>
 *   <li>Spring 生态里所有异常都是 RuntimeException，保持一致</li>
 * </ul>
 */
@Getter
public class BizException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 业务统一的返回信息
     */
    private final ResultCode resultCode;

    /**
     * 使用构造器 完全使用 枚举值规定的 code 和 message
     */
    public BizException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.resultCode = resultCode;
    }

    /**
     * 灵活的给出 可自定义的 message
     */
    public BizException(ResultCode resultCode, String message) {
        super(message);
        this.resultCode = resultCode;
    }

    public BizException(ResultCode resultCode, Throwable cause) {
        super(resultCode.getMessage(), cause);
        this.resultCode = resultCode;
    }


}
