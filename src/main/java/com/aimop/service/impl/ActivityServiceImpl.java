package com.aimop.service.impl;

import com.aimop.annotation.OperationLog;
import com.aimop.common.exception.BizException;
import com.aimop.common.result.PageResult;
import com.aimop.common.result.ResultCode;
import com.aimop.dto.ActivityAuditDTO;
import com.aimop.dto.ActivityCreateDTO;
import com.aimop.dto.ActivityQueryDTO;
import com.aimop.entity.Activity;
import com.aimop.entity.ActivityAuditLog;
import com.aimop.enums.ActivityAction;
import com.aimop.enums.ActivityStatus;
import com.aimop.mapper.ActivityAuditLogMapper;
import com.aimop.mapper.ActivityMapper;
import com.aimop.service.ActivityService;
import com.aimop.statemachine.ActivityStateMachine;
import com.aimop.util.UserContext;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Objects;

@Slf4j
@Service
public class ActivityServiceImpl implements ActivityService {

    @Resource
    ActivityMapper activityMapper;

    @Resource
    ActivityStateMachine activityStateMachine;

    @Resource
    ActivityAuditLogMapper activityAuditLogMapper;


    @OperationLog(module = "活动管理", operation = "活动创建")
    @Override
    public Long create(ActivityCreateDTO dto) {
        LocalDateTime startTime = dto.getStartTime();
        LocalDateTime endTime = dto.getEndTime();
        if (startTime != null && endTime != null && endTime.isBefore(startTime)) {
            log.info("创建活动失败 | traceId={} | startTime={} | endTime={}", MDC.get("traceId"), startTime, endTime);
            throw new BizException(ResultCode.PARAM_INVALID);
        }
        Activity activity = new Activity();
        activity.setActivityName(dto.getActivityName());
        activity.setStatus(ActivityStatus.DRAFT.getCode());
        activity.setCreatorId(UserContext.getUserId());
        activity.setPerLimit(dto.getPerLimit());
        activity.setStartTime(startTime);
        activity.setEndTime(endTime);
        activity.setActivityType(dto.getActivityType());
        activity.setTotalStock(dto.getTotalStock());
        activityMapper.insert(activity);
        return activity.getId();
    }

    @Override
    public Activity getById(Long id) {
        if (id == null) {
            log.info("查询参数缺失 | traceId={}", MDC.get("traceId"));
            throw new BizException(ResultCode.PARAM_MISSING);
        }
        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            log.info("活动不存在 | traceId={}", MDC.get("traceId"));
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        return activity;
    }

    /**
     * 审批接口需要加上事务
     *
     * @param id  活动编码
     * @param dto 活动审批信息
     */
    @OperationLog(module = "活动管理", operation = "活动审批")
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id, ActivityAuditDTO dto) {
        //  第一步 通过id找活动
        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            log.info("活动不存在 | traceId={} | activityId={}", MDC.get("traceId"), id);
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        /**
         *   第二步 校验审批
         *   1.当活动处于 草稿/已驳回/已通过/进行中 状态时,只有活动创建人才能进行 提交审批/重新编辑/上线/下线 操作
         *   2.当活动处于 待审批 状态时 只有审批人才能进行 通过/驳回 操作
         */
        checkPermission(activity, dto);
        //  先记下当前状态
        Integer fromStatus = activity.getStatus();
        //  执行状态流转 用状态机
        activityStateMachine.execute(activity, dto.getAction(), dto);
        //  更新活动
        activityMapper.updateById(activity);
        //  写入审批流转日志
        activityAuditLogMapper.insert(buildAuditLog(activity, dto, fromStatus));
    }

    private void checkPermission(Activity activity, ActivityAuditDTO dto) {
        //  当前登录人 Id
        Long currentUserId = UserContext.getUserId();
        //  活动创建人 Id
        Long creatorId = activity.getCreatorId();
        ActivityAction action = dto.getAction();
        if (action == null) {
            throw new BizException(ResultCode.PARAM_MISSING);
        }
        switch (action) {
            case SUBMITTED:
            case RE_EDIT:
            case ONLINE:
            case OFFLINE:
                if (!Objects.equals(currentUserId, creatorId)) {
                    log.info("权限校验失败,无权进行此操作 | traceId={} | action={} | currentUserId={} | creatorId={}", MDC.get("traceId"), action, currentUserId, creatorId);
                    throw new BizException(ResultCode.FORBIDDEN);
                }
                break;
            case APPROVED:
            case REJECTED:
                //  按道理讲 只有拥有审批权限的账号 能进行操作,当前先只进行和创建Id的判断
                if (Objects.equals(currentUserId, creatorId)) {
                    log.info("权限校验失败,无权进行此操作 | traceId={} | action={} | currentUserId={} | creatorId={}", MDC.get("traceId"), action, currentUserId, creatorId);
                    throw new BizException(ResultCode.FORBIDDEN);
                }
                break;
            default:
                // 防止新增动作时忘记加权限校验
                log.warn("未支持的操作动作 | traceId={} | action={}", MDC.get("traceId"), action);
                throw new BizException(ResultCode.PARAM_INVALID);
        }
    }

    private ActivityAuditLog buildAuditLog(Activity activity, ActivityAuditDTO dto, Integer fromStatus) {
        ActivityAuditLog activityAuditLog = new ActivityAuditLog();
        activityAuditLog.setActivityId(activity.getId());
        activityAuditLog.setAction(dto.getAction().getCode());
        activityAuditLog.setFromStatus(fromStatus);
        activityAuditLog.setToStatus(activity.getStatus());
        activityAuditLog.setOpinion(dto.getOpinion());
        activityAuditLog.setAuditorId(UserContext.getUserId());
        return activityAuditLog;
    }

    @Override
    public PageResult<Activity> page(ActivityQueryDTO dto) {
        LambdaQueryWrapper<Activity> wrapper = new LambdaQueryWrapper<Activity>()
                //  通过 活动名称模糊查询
                .like(StringUtils.hasText(dto.getActivityName()), Activity::getActivityName, dto.getActivityName())
                //  通过 活动状态查询
                .eq(dto.getStatus() != null, Activity::getStatus, dto.getStatus())
                //  通过 活动类型查询
                .eq(dto.getActivityType() != null, Activity::getActivityType, dto.getActivityType())
                //  通过 创建人查询
                .eq(dto.getCreatorId() != null, Activity::getCreatorId, dto.getCreatorId())
                //  按照创建时间倒序排序
                .orderByDesc(Activity::getCreateTime);
        Page<Activity> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        Page<Activity> activityPage = activityMapper.selectPage(page, wrapper);
        return new PageResult<>(activityPage.getRecords(), activityPage.getTotal(), activityPage.getCurrent(), activityPage.getSize());
    }
}
