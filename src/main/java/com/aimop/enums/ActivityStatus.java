package com.aimop.enums;

import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import lombok.Getter;

/**
 * 活动状态 枚举定义
 */
@Getter
public enum ActivityStatus {

    /**
     * 草稿
     */
    DRAFT(0, "草稿"),
    /**
     * 待审批
     */
    PENDING(1, "待审批"),
    /**
     * 已通过
     */
    APPROVED(2, "已通过"),
    /**
     * 已驳回
     */
    REJECTED(3, "已驳回"),
    /**
     * 进行中
     */
    PROCESSING(4, "进行中"),
    /**
     * 已下线
     */
    OFFLINE(5, "已下线");

    /**
     * 状态码
     */
    private final Integer code;
    /**
     * 状态名称
     */
    private final String message;

    /**
     * 构造器
     *
     * @param code    状态码
     * @param message 状态名称
     */
    ActivityStatus(Integer code, String message) {
        this.code = code;
        this.message = message;
    }

    /**
     * 提供一个 通过 code 查询状态的方法
     */
    public static ActivityStatus of(Integer code){
        for (ActivityStatus s : values()){
            if (s.code.equals(code)){
                return s;
            }
        }
        throw new BizException(ResultCode.ACTIVITY_STATUS_ILLEGAL);
    }
}
