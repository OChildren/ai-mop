package com.aimop.dto;

import com.aimop.enums.ActivityAction;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 活动审批时 需要携带的内容
 */
@Data
public class ActivityAuditDTO {

    /**
     * 动作
     */
    @NotNull(message = "操作动作不能为空")
    private ActivityAction action;

    /**
     * 审批意见
     */
    private String opinion;

    /**
     * 审批人Id
     */
    private Long auditorId;
}
