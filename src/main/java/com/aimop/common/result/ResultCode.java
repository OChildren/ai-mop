package com.aimop.common.result;


import lombok.Data;
import lombok.Getter;

/**
 * 统一错误码枚举
 *
 * 【为什么要用枚举而不是常量类？】
 * 1. 枚举天然不可重复，编译期就能查重
 * 2. code 和 message 绑在一起，不会出现"用错码配错提示"
 * 3. IDE 能自动补全，比到处 grep 常量快
 * 4. 加新错误码时，语义清晰（都是一个 ResultCode 的成员）
 */
@Getter
public enum ResultCode {

    //  开始设置响应常量
    //  成功
    SUCCESS(0,"操作成功"),

    //  1xxxxx 业务异常
    ACTIVITY_NOT_FOUND(100001,"活动不存在"),
    ACTIVITY_STATUS_ILLEGAL(100002,"活动状态不允许此操作"),
    COUPON_ALREADY_RECEIVED(100003,"您已领取过该优惠券"),
    COUPON_SOLD_OUT(100004,"优惠券已被抢光"),
    USER_NOT_FOUND(100005,"用户不存在"),
    USER_OR_PASSWORD_ERROR(100006,"用户名或密码错误"),

    //  2xxxxx 参数校验
    PARAM_INVALID(200001,"请求参数不合法"),
    PARAM_MISSING(200002,"缺少必要的请求参数"),

    //  3xxxxx 权限认证
    UNAUTHORIZED(300001,"未登录或登录已过期"),
    FORBIDDEN(300002,"无权执行此操作"),
    TOKEN_EXPIRED(300003,"登录已过期，请重新登录"),

    //  4xxxxx 限流熔断
    TOO_MANY_REQUESTS(400001,"请求过于频繁，请稍后再试"),
    AI_SERVICE_UNAVAILABLE(400002,"AI服务暂不可用，请稍后再试"),

    //  5xxxxx 系统错误
    SYSTEM_ERROR(50000,"系统繁忙，请联系管理员");

    //  响应编码
    private final Integer code;
    //  响应信息
    private final String message;

    ResultCode(Integer code, String message) {
        this.code = code;
        this.message = message;
    }
}
