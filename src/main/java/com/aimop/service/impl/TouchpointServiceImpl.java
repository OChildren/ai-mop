package com.aimop.service.impl;

import com.aimop.entity.ActivityTouchpoint;
import com.aimop.mapper.ActivityTouchpointMapper;
import com.aimop.mq.message.TouchpointMessage;
import com.aimop.mq.producer.TouchpointProducer;
import com.aimop.service.TouchpointService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendResult;
import org.slf4j.MDC;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
public class TouchpointServiceImpl implements TouchpointService {

    /**
     * 兜底单轮上限 —— 和 D2 补偿任务同思路，防止一次捞太多把定时任务拖死
     */
    private static final int RESEND_BATCH_LIMIT = 100;

    @Resource
    private ActivityTouchpointMapper activityTouchpointMapper;
    @Resource
    private TouchpointProducer touchpointProducer;

    @Override
    public Long scheduleTouch(ActivityTouchpoint touchpoint, long delaySeconds) {
        /*
         * ★ planTime 必须在 Service 里算，Controller 不许自己算：
         *   计划时刻 = now + delaySeconds，两者必须出自同一次时钟读数。
         *   分两处各取一次 now，延迟精度验证就会出现无意义的偏差。
         */
        touchpoint.setPlanTime(LocalDateTime.now().plusSeconds(delaySeconds));
        touchpoint.setSeq(1);          // 延迟消息是单条动作，序号固定为 1
        touchpoint.setStatus(0);

        //  先落表，再发消息（D2 的教训：反过来会在崩溃时丢数据且无法补偿）
        try {
            activityTouchpointMapper.insert(touchpoint);
        } catch (DuplicateKeyException e) {
            //  重复预约不是错误，返回已有记录ID，不要抛 500
            ActivityTouchpoint exist = activityTouchpointMapper.selectOne(
                    new LambdaQueryWrapper<ActivityTouchpoint>()
                            .eq(ActivityTouchpoint::getActivityId, touchpoint.getActivityId())
                            .eq(ActivityTouchpoint::getUserId, touchpoint.getUserId())
                            .eq(ActivityTouchpoint::getTouchType, touchpoint.getTouchType())
                            .eq(ActivityTouchpoint::getSeq, 1)
                            .select(ActivityTouchpoint::getId));
            log.info("触达重复预约，返回已有记录 | traceId={} | id={}", MDC.get("traceId"),
                    exist == null ? null : exist.getId());
            return exist == null ? -1L : exist.getId();
        }

        SendResult sendResult = touchpointProducer.sendDelay(buildMessage(touchpoint), delaySeconds);
        if (sendResult == null) {
            //  ★ 不删记录！status=0 + plan_time 到期后由兜底任务补发。
            //     这正是「落表才是真实数据源」的落点。
            log.error("延迟消息发送失败，留待兜底补发 | traceId={} | touchpointId={}",
                    MDC.get("traceId"), touchpoint.getId());
            return -1L;
        }

        touchpoint.setMsgId(sendResult.getMsgId());
        //  只更新 msg_id 这一列，绝不用 updateById（会覆盖消费端刚改的 status）
        activityTouchpointMapper.updateMsgId(touchpoint.getId(), sendResult.getMsgId());
        return touchpoint.getId();
    }

    @Override
    public int sendOrderlyBatch(Long activityId, Long userId, String touchType, int count) {
        LocalDateTime now = LocalDateTime.now();
        int success = 0;

        for (int i = 1; i <= count; i++) {
            ActivityTouchpoint record = new ActivityTouchpoint();
            record.setActivityId(activityId);
            record.setUserId(userId);
            record.setTouchType(touchType);
            record.setSeq(i);            // ★ 每条顺序消息单独落一行，唯一键靠 seq 区分
            record.setPlanTime(now);     // 顺序消息即时投递，计划时刻 = 现在
            record.setStatus(0);

            try {
                activityTouchpointMapper.insert(record);
            } catch (DuplicateKeyException e) {
                //  同一批已发过：跳过这条，不中断整批
                log.info("顺序触达重复，跳过 | traceId={} | seq={}", MDC.get("traceId"), i);
                continue;
            }

            SendResult sendResult = touchpointProducer.sendOrderly(
                    buildMessage(record), String.valueOf(userId));
            if (sendResult == null) {
                /*
                 * ★ 发送失败必须删掉刚落的表记录：
                 *   顺序消息是同步立即投递，失败当场可知，不存在
                 *   「Broker 长期持有延迟消息后丢失」的时间窗；
                 *   留着会撞唯一键挡住下次重试，也会污染验证数据。
                 */
                activityTouchpointMapper.deleteById(record.getId());
                log.error("顺序消息发送失败，已回滚记录 | traceId={} | seq={}", MDC.get("traceId"), i);
                continue;
            }

            record.setMsgId(sendResult.getMsgId());
            //  只更新 msg_id，避免把 status=0 写回去覆盖消费结果
            activityTouchpointMapper.updateMsgId(record.getId(), sendResult.getMsgId());
            success++;
        }
        return success;
    }

    @Override
    public int resendOverdue() {
        List<ActivityTouchpoint> overdue = activityTouchpointMapper.selectOverdue(RESEND_BATCH_LIMIT);
        int sent = 0;

        for (ActivityTouchpoint record : overdue) {
            /*
             * ★ 补发统一走顺序发送：
             *   延迟消息只有一条，走顺序发无副作用；
             *   若扫到的是顺序消息记录，用普通 syncSend 会丢掉 hashKey、破坏 FIFO。
             */
            SendResult result = touchpointProducer.sendOrderly(
                    buildMessage(record), String.valueOf(record.getUserId()));
            if (result == null) {
                log.error("兜底补发失败 | traceId={} | touchpointId={}",
                        MDC.get("traceId"), record.getId());
                continue;
            }

            record.setMsgId(result.getMsgId());
            //  补发回填同样只改 msg_id
            activityTouchpointMapper.updateMsgId(record.getId(), result.getMsgId());
            sent++;
            log.info("兜底补发完成 | traceId={} | touchpointId={} | seq={} | planTime={}",
                    MDC.get("traceId"), record.getId(), record.getSeq(), record.getPlanTime());
        }
        /*
         * ★ 为什么不做「补发过就标记」：
         *   投递侧是「至少一次」，一行未被消费时每个周期都会补发，这是期望行为
         *   —— 消息没到就一直重试，直到消费成功。重复投递由消费端 CAS 幂等兜住，
         *   这才是「至少一次 + 幂等 = 恰好一次效果」的完整闭环，不需要额外状态列。
         */
        return sent;
    }

    private TouchpointMessage buildMessage(ActivityTouchpoint t) {
        TouchpointMessage message = new TouchpointMessage();
        message.setTouchpointId(t.getId());
        message.setActivityId(t.getActivityId());
        message.setUserId(t.getUserId());
        message.setTouchType(t.getTouchType());
        message.setSeq(t.getSeq());
        message.setPlanTime(t.getPlanTime());
        return message;
    }
}
