package com.aimop.statemachine.transition;

import com.aimop.dto.ActivityAuditDTO;
import com.aimop.entity.Activity;
import com.aimop.enums.ActivityAction;
import com.aimop.enums.ActivityStatus;
import com.aimop.statemachine.StateTransition;
import org.springframework.stereotype.Component;

/**
 * 提交类
 * 草稿 → 待审批
 */
@Component
public class SubmitTransition implements StateTransition {
    /**
     * 当前状态
     */
    @Override
    public ActivityStatus from() {
        return ActivityStatus.DRAFT;
    }

    /**
     * 目标状态
     */
    @Override
    public ActivityStatus to() {
        return ActivityStatus.PENDING;
    }

    /**
     * from 到 to 的动作
     */
    @Override
    public ActivityAction action() {
        return ActivityAction.SUBMITTED;
    }

    @Override
    public void execute(Activity activity, ActivityAuditDTO audit) {
        //  这里需要更新活动的状态
        activity.setStatus(to().getCode());
        //  记录审批意见
        activity.setAuditOpinion(audit.getOpinion());
    }
}
