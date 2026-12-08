package com.aimop.enums;

import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import lombok.Getter;

import java.util.Objects;

@Getter
public enum AiTaskStatus {

    PENDING(0, "待执行"),
    RUNNING(1, "执行中"),
    SUCCESS(2, "成功"),
    FAILED(3, "失败");

    private final Integer code;
    private final String message;

    AiTaskStatus(Integer code, String message) {
        this.code = code;
        this.message = message;
    }

    /**
     * 通过 code 反查枚举，查不到说明数据脏或代码写错了
     */
    public static AiTaskStatus of(Integer code) {
        for (AiTaskStatus aiTaskStatus : values()){
            if (Objects.equals(aiTaskStatus.code, code)){
                return aiTaskStatus;
            }
        }
        throw new BizException(ResultCode.AI_TASK_STATUS_ILLEGAL, "非法的AI任务状态");
    }

    /**
     * 是否终态：到了终态就不会再变
     */
    public boolean isTerminal() {
        return this == SUCCESS || this == FAILED;
    }
}
