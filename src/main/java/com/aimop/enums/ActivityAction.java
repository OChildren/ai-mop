package com.aimop.enums;

import lombok.Getter;

/**
 * 审批动作枚举
 */
@Getter
public enum ActivityAction {

    /**
     * 提交审批
     */
    SUBMITTED(1, "提交"),
    /**
     * 通过审批
     */
    APPROVED(2, "通过"),
    /**
     * 驳回
     */
    REJECTED(3, "驳回"),
    /**
     * 上线
     */
    ONLINE(4, "上线"),
    /**
     * 下线
     */
    OFFLINE(5, "下线"),
    /**
     * 重新编辑
     */
    RE_EDIT(6, "重新编辑");

    /**
     * 动作编码
     */
    private final Integer code;

    /**
     * 动作名称
     */
    private final String message;

    ActivityAction(Integer code, String message) {
        this.code = code;
        this.message = message;
    }
}
