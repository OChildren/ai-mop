package com.aimop.statemachine.transition;

import com.aimop.dto.ActivityAuditDTO;
import com.aimop.entity.Activity;
import com.aimop.enums.ActivityAction;
import com.aimop.enums.ActivityStatus;
import com.aimop.statemachine.StateTransition;
import org.springframework.stereotype.Component;

/**
 * 下线类
 * 进行中 → 已下线
 */
@Component
public class OfflineTransition implements StateTransition {
    @Override
    public ActivityStatus from() {
        return ActivityStatus.PROCESSING;
    }

    @Override
    public ActivityStatus to() {
        return ActivityStatus.OFFLINE;
    }

    @Override
    public ActivityAction action() {
        return ActivityAction.OFFLINE;
    }

    @Override
    public void execute(Activity activity, ActivityAuditDTO audit) {
        activity.setStatus(to().getCode());
        activity.setAuditOpinion(audit.getOpinion());
    }
}
