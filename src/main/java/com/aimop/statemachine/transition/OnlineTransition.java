package com.aimop.statemachine.transition;

import com.aimop.dto.ActivityAuditDTO;
import com.aimop.entity.Activity;
import com.aimop.enums.ActivityAction;
import com.aimop.enums.ActivityStatus;
import com.aimop.statemachine.StateTransition;
import org.springframework.stereotype.Component;

/**
 * 上线类
 * 已通过 → 进行中
 */
@Component
public class OnlineTransition implements StateTransition {
    @Override
    public ActivityStatus from() {
        return ActivityStatus.APPROVED;
    }

    @Override
    public ActivityStatus to() {
        return ActivityStatus.PROCESSING;
    }

    @Override
    public ActivityAction action() {
        return ActivityAction.ONLINE;
    }

    @Override
    public void execute(Activity activity, ActivityAuditDTO audit) {
        activity.setStatus(to().getCode());
        activity.setAuditOpinion(audit.getOpinion());
    }
}
