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
import com.aimop.enums.ActivityType;
import com.aimop.mapper.ActivityAuditLogMapper;
import com.aimop.mapper.ActivityMapper;
import com.aimop.service.ActivityCacheService;
import com.aimop.service.ActivityService;
import com.aimop.service.CouponService;
import com.aimop.statemachine.ActivityStateMachine;
import com.aimop.util.ExcelUtil;
import com.aimop.util.UserContext;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.OutputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class ActivityServiceImpl implements ActivityService {

    @Resource
    ActivityMapper activityMapper;

    @Resource
    ActivityStateMachine activityStateMachine;

    @Resource
    ActivityAuditLogMapper activityAuditLogMapper;

    @Resource
    ActivityCacheService activityCacheService;

    @Resource
    RedissonClient redissonClient;

    @Resource
    CouponService couponService;

    @Value("${cache.activity.lock-enabled}")
    private boolean lockEnable;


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

        //  测试时需要开关 真正生产业务场景无需开关验证
        lockEnable = true;
        //  设置一个锁开关 来验证缓存击穿现象
        if (lockEnable) {
            //  启用互斥锁
            //  新加入查缓存内容
            /**
             * 会有三种情况
             * 1.cacheActivity == null
             * 2.cacheActivity.getId() == NULL_MARK_SIMPLE 要告知调用方活动不存在 请勿频繁查询
             * 3.cacheActivity有正常的值
             */
            Activity cacheActivity = activityCacheService.get(id);
            if (cacheActivity == null) {
                //  启用可重入互斥锁 解决缓存击穿问题 begin
                //  缓存未命中
                RLock lock = redissonClient.getLock("lock:activity:detail:" + id);
                //  启用互斥锁 解决缓存击穿问题 end
                try {
                    if (!lock.tryLock(5, 10, TimeUnit.SECONDS)) {
                        //  等待了5秒后 这里没拿到锁
                        log.warn("获取缓存重建锁超时 | traceId={} | activityId={}", MDC.get("traceId"), id);
                        throw new BizException(ResultCode.SYSTEM_ERROR);
                    }
                    //  双重缓存检查 到这里是拿到了锁 但是不确定在上方等待过程中 是否已经有线程拿到锁重建了缓存 所以这里再进行一次缓存查询;
                    Activity activityCached = activityCacheService.get(id);
                    if (activityCached != null) {
                        if (ActivityCacheServiceImpl.NULL_MARK_SIMPLE.equals(activityCached.getId())) {
                            //  说明不存在的活动被频繁查询
                            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
                        }
                        //  说明缓存成功直接返回
                        return activityCached;
                    }
                    //  说明活动信息并没有写入缓存 此时查询db
                    Activity activity = activityMapper.selectById(id);
                    //  开始写入缓存
                    if (activity == null) {
                        //  说明活动为空 写入缓存 防止有攻击频繁查询
                        activityCacheService.set(null, id);
                        log.info("活动不存在,写入NULL_MARK防止被频繁查询 | traceId={} | activityId={}", MDC.get("traceId"), id);
                        throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
                    }
                    //  活动存在 写入缓存返回查询的值
                    activityCacheService.set(activity, id);
                    return activity;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    log.warn("系统异常 | traceId={} | errorMessage={}", MDC.get("traceId"), e.getMessage(), e);
                    throw new BizException(ResultCode.SYSTEM_ERROR);
                } finally {
                    //  必须判断当前线程是否持有锁 如果持有锁需要释放
                    if (lock.isHeldByCurrentThread()) {
                        lock.unlock();
                    }
                }
            } else if (ActivityCacheServiceImpl.NULL_MARK_SIMPLE.equals(cacheActivity.getId())) {
                //  说明不存在的活动被频繁查询
                log.warn("不存在的活动正在被频繁查询 | traceId={} | activityId={}", MDC.get("traceId"), id);
                throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
            } else {
                //  有正常的活动值
                return cacheActivity;
            }
        } else {
            //  关闭互斥锁
            Activity cacheActivity = activityCacheService.get(id);
            if (cacheActivity == null) {

                //  说明活动信息并没有写入缓存 此时查询db
                Activity activity = activityMapper.selectById(id);
                //  开始写入缓存
                if (activity == null) {
                    //  说明活动为空 写入缓存 防止有攻击频繁查询
                    activityCacheService.set(null, id);
                    log.info("活动不存在,写入NULL_MARK防止被频繁查询 | traceId={} | activityId={}", MDC.get("traceId"), id);
                    throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
                }
                //  活动存在 写入缓存返回查询的值
                activityCacheService.set(activity, id);
                return activity;
            } else if (ActivityCacheServiceImpl.NULL_MARK_SIMPLE.equals(cacheActivity.getId())) {
                //  说明不存在的活动被频繁查询
                log.warn("不存在的活动正在被频繁查询 | traceId={} | activityId={}", MDC.get("traceId"), id);
                throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
            } else {
                //  有正常的活动值
                return cacheActivity;
            }
        }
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
        //  更新db的活动信息
        activityMapper.updateById(activity);
        //  更新缓存中活动信息 遵循先更新db后更新缓存的原则,减少缓存不一致的窗口期
        //  删除缓存活动内容
        activityCacheService.delete(id);
        //  写入审批流转日志
        activityAuditLogMapper.insert(buildAuditLog(activity, dto, fromStatus));
        //  新增 如果活动状态流转后是进行中 需要将活动的券的数量同步至Redis
        if (ActivityStatus.PROCESSING.getCode().equals(activity.getStatus())) {
            //  将券的数量同步至Redis
            couponService.initStock(activity.getId(), activity.getTotalStock());
        }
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

    @Override
    @OperationLog(module = "活动管理", operation = "活动数据导出")
    public void export(ActivityQueryDTO dto, OutputStream outputStream) {
        //  分批查询
        int batchSize = 1000;
        int pageNo = 1;
        //  通过工具创建流式导出
        SXSSFWorkbook workbook = ExcelUtil.createWorkbook();
        try {
            //  创建sheet 填写表头
            Sheet sheet = ExcelUtil.createSheet(workbook, "活动列表",
                    List.of("活动ID", "活动名称", "类型", "状态", "活动开始时间",
                            "活动结束时间", "总库存", "每人限领数量", "创建人ID", "审批意见"));
            //  列宽
            ExcelUtil.setColumnWidth(sheet, 0, 10);
            ExcelUtil.setColumnWidth(sheet, 1, 30);
            ExcelUtil.setColumnWidth(sheet, 4, 20);
            ExcelUtil.setColumnWidth(sheet, 5, 20);
            //  为什么从 1 开始 因为 0 是表头
            int rowIndex = 1;
            while (true) {
                List<Activity> activities = queryBatch(dto, pageNo, batchSize);
                if (activities.isEmpty()) {
                    //  说明这一页没有查询到数据 跳出循环
                    break;
                }
                //  不为空 开始调用方法 写入行数据
                for (Activity activity : activities) {
                    //  rowIndex++ 使用后自动 +1
                    ExcelUtil.writeRow(sheet, rowIndex++,
                            //  活动ID
                            activity.getId(),
                            //  活动名称
                            activity.getActivityName(),
                            //  类型 1=满减 2=折扣 3=赠品 4=抽奖
                            ActivityType.activityName(activity.getActivityType()),
                            //  状态
                            ActivityStatus.of(activity.getStatus()).getMessage(),
                            //  活动开始时间
                            activity.getStartTime(),
                            //  活动结束时间
                            activity.getEndTime(),
                            //  总库存
                            activity.getTotalStock(),
                            //  每人限领数量
                            activity.getPerLimit(),
                            //  创建人ID
                            activity.getCreatorId(),
                            //  审批意见
                            activity.getAuditOpinion()
                    );
                }
                pageNo++;
            }
            workbook.write(outputStream);
            outputStream.flush();
        } catch (Exception e) {
            log.error("导出功能出现异常 | traceId={} | errorMessage={}", MDC.get("traceId"), e.getMessage(), e);
            throw new BizException(ResultCode.SYSTEM_ERROR);
        } finally {
            //  无论成功与否 都要删除临时文件
            ExcelUtil.dispose(workbook);
        }
    }


    /**
     * 提供一个 批量查询的接口
     *
     * @param dto       查询条件
     * @param pageNo    页码
     * @param batchSize 页面大小
     * @return 查询结果
     */
    private List<Activity> queryBatch(ActivityQueryDTO dto, int pageNo, int batchSize) {
        //  查询条件应和分页查询一致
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
        //  这里的 页码 和 页面大小 由方法传入
        Page<Activity> page = new Page<>(pageNo, batchSize);
        Page<Activity> activityPage = activityMapper.selectPage(page, wrapper);
        return activityPage.getRecords();
    }
}
