package com.aimop.statemachine;

import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import com.aimop.dto.ActivityAuditDTO;
import com.aimop.entity.Activity;
import com.aimop.enums.ActivityAction;
import com.aimop.enums.ActivityStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 活动状态机
 *
 * <p>【作用】统一管理活动状态的流转规则
 * <ul>
 *   <li>每条流转（草稿→待审批、待审批→已通过...）是一个独立的 StateTransition 实现类</li>
 *   <li>Spring 自动把所有实现类收集进 List 注入到构造器，容器转成 Map</li>
 *   <li>新增一条流转规则 = 加一个类，<b>不用改任何已有代码</b>（开闭原则）</li>
 * </ul>
 *
 * <p>【为什么要用 Map 而不是 if-else】
 * 状态判断散在各处时，加一个状态要改 N 个地方；
 * 收敛到这里后，流转规则集中可读，加流转只需加类。
 */
@Slf4j
@Component
public class ActivityStateMachine {

    private final Map<ActivityAction, StateTransition> transitions = new HashMap<>();

    @Autowired
    public ActivityStateMachine(List<StateTransition> list) {
        for (StateTransition t : list) {
            transitions.put(t.action(), t);
        }
        log.info("状态机初始化，注册 {} 条流转: {}", list.size(), transitions.keySet());
    }

    public void execute(Activity activity, ActivityAction action, ActivityAuditDTO audit) {
        //  查询当前活动的状态
        ActivityStatus status = ActivityStatus.of(activity.getStatus());
        //  获取当前动作对应的 状态机
        StateTransition stateTransition = transitions.get(action);
        //  判断状态机是否为空 并且 要判断 活动的当前状态 和 状态机的当前状态是否一致
        if (stateTransition == null || stateTransition.from() != status) {
            throw new BizException(ResultCode.ACTIVITY_STATUS_ILLEGAL);
        }
        stateTransition.execute(activity, audit);
    }
}
