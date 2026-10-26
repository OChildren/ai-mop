package com.aimop.statemachine;

import com.aimop.dto.ActivityAuditDTO;
import com.aimop.entity.Activity;
import com.aimop.enums.ActivityAction;
import com.aimop.enums.ActivityStatus;

/**
 * 状态机接口
 */
public interface StateTransition {
    /**
     * 当前状态
     */
    ActivityStatus from();
    /**
     * 目标状态
     */
    ActivityStatus to();
    /**
     * 动作
     */
    ActivityAction action();
    /**
     * 执行方法
     */
    void execute(Activity activity, ActivityAuditDTO audit);
}
