package com.aimop.statemachine.transition;

import com.aimop.dto.ActivityAuditDTO;
import com.aimop.entity.Activity;
import com.aimop.enums.ActivityAction;
import com.aimop.enums.ActivityStatus;
import com.aimop.statemachine.StateTransition;
import org.springframework.stereotype.Component;

/**
 * 审批类
 * 待审核 → 已驳回
 */
@Component
public class RejectTransition implements StateTransition {
    @Override
    public ActivityStatus from() {
        return ActivityStatus.PENDING;
    }

    @Override
    public ActivityStatus to() {
        return ActivityStatus.REJECTED;
    }

    @Override
    public ActivityAction action() {
        return ActivityAction.REJECTED;
    }

    @Override
    public void execute(Activity activity, ActivityAuditDTO audit) {
        activity.setStatus(to().getCode());
        activity.setAuditOpinion(audit.getOpinion());
    }
}
