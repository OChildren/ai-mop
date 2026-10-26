package com.aimop.statemachine.transition;

import com.aimop.dto.ActivityAuditDTO;
import com.aimop.entity.Activity;
import com.aimop.enums.ActivityAction;
import com.aimop.enums.ActivityStatus;
import com.aimop.statemachine.StateTransition;
import org.springframework.stereotype.Component;

/**
 * 审批类
 * 待审批 → 已通过
 */
@Component
public class ApproveTransition implements StateTransition {
    @Override
    public ActivityStatus from() {
        return ActivityStatus.PENDING;
    }

    @Override
    public ActivityStatus to() {
        return ActivityStatus.APPROVED;
    }

    @Override
    public ActivityAction action() {
        return ActivityAction.APPROVED;
    }

    @Override
    public void execute(Activity activity, ActivityAuditDTO audit) {
        activity.setStatus(to().getCode());
        activity.setAuditOpinion(audit.getOpinion());
    }
}
