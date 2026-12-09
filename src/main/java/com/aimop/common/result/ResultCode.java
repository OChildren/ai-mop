package com.aimop.common.result;


import lombok.Getter;

/**
 * 统一错误码枚举
 * <p>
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
    SUCCESS(0, "操作成功"),

    //  1xxxxx 业务异常
    ACTIVITY_NOT_FOUND(10001, "活动不存在"),
    ACTIVITY_STATUS_ILLEGAL(10002, "活动状态不允许此操作"),
    COUPON_ALREADY_RECEIVED(10003, "您已领取过该优惠券"),
    COUPON_SOLD_OUT(10004, "优惠券已被抢光"),
    USER_NOT_FOUND(10005, "用户不存在"),
    USER_OR_PASSWORD_ERROR(10006, "用户名或密码错误"),
    USER_STATUS_ERROR(10007, "账号状态异常"),
    AI_TASK_STATUS_ILLEGAL(10008, "AI任务状态非法"),
    AI_TASK_NOT_FOUND(10009, "任务不存在或无权查看"),


    //  2xxxxx 参数校验
    PARAM_INVALID(20001, "请求参数不合法"),
    PARAM_MISSING(20002, "缺少必要的请求参数"),

    //  3xxxxx 权限认证
    UNAUTHORIZED(30001, "未登录或登录已过期"),
    FORBIDDEN(30002, "无权执行此操作"),
    TOKEN_EXPIRED(30003, "登录已过期，请重新登录"),
    ALREADY_LOGOUT(30004, "您已退出登录，请重新登录"),

    //  4xxxxx 限流熔断
    TOO_MANY_REQUESTS(40001, "请求过于频繁，请稍后再试"),
    AI_SERVICE_UNAVAILABLE(40002, "AI服务暂不可用，请稍后再试"),

    //  5xxxxx 系统错误
    SYSTEM_ERROR(50000, "系统繁忙，请联系管理员");

    //  响应编码
    private final Integer code;
    //  响应信息
    private final String message;

    ResultCode(Integer code, String message) {
        this.code = code;
        this.message = message;
    }
}
