package com.aimop.statemachine.transition;

import com.aimop.dto.ActivityAuditDTO;
import com.aimop.entity.Activity;
import com.aimop.enums.ActivityAction;
import com.aimop.enums.ActivityStatus;
import com.aimop.statemachine.StateTransition;
import org.springframework.stereotype.Component;

/**
 * 重新编辑类
 * 已驳回 → 草稿
 */
@Component
public class ReEditTransition implements StateTransition {
    @Override
    public ActivityStatus from() {
        return ActivityStatus.REJECTED;
    }

    @Override
    public ActivityStatus to() {
        return ActivityStatus.DRAFT;
    }

    @Override
    public ActivityAction action() {
        return ActivityAction.RE_EDIT;
    }

    @Override
    public void execute(Activity activity, ActivityAuditDTO audit) {
        activity.setStatus(to().getCode());
        activity.setAuditOpinion(audit.getOpinion());
    }
}
