package com.aimop.service.impl;

import com.aimop.entity.ActivityTouchpoint;
import com.aimop.mapper.ActivityTouchpointMapper;
import com.aimop.mq.message.TouchpointMessage;
import com.aimop.mq.producer.TouchpointProducer;
import com.aimop.service.TouchpointService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class TouchpointServiceImpl implements TouchpointService {

    @Resource
    private ActivityTouchpointMapper activityTouchpointMapper;
    @Resource
    private TouchpointProducer touchpointProducer;

    @Override
    public Long scheduleTouch(ActivityTouchpoint touchpoint, long delaySeconds) {
        //  先将需要延迟发送的消息落表
        activityTouchpointMapper.insert(touchpoint);
        //  发送延迟消息
        TouchpointMessage message = new TouchpointMessage();
        message.setTouchpointId(touchpoint.getId());
        message.setTouchType(touchpoint.getTouchType());
        message.setActivityId(touchpoint.getActivityId());
        message.setUserId(touchpoint.getUserId());
        message.setPlanTime(touchpoint.getPlanTime());
        SendResult sendResult = touchpointProducer.sendDelay(message, delaySeconds);
        if (sendResult.getSendStatus() != SendStatus.SEND_OK) {
            //  发送失败
            log.error("消息发送状态异常 | traceId={} | msgId={} | status={}", MDC.get("traceId"), sendResult.getMsgId(), sendResult.getSendStatus());
            return -1L;
        }
        //  发送成功 回填msgId
        touchpoint.setMsgId(sendResult.getMsgId());
        activityTouchpointMapper.updateById(touchpoint);
        return touchpoint.getId();
    }

    @Override
    public int sendOrderlyBatch(Long activityId, Long userId, String touchType, int count) {
        //  先落表
        ActivityTouchpoint activityTouchpoint = new ActivityTouchpoint();
        activityTouchpoint.setActivityId(activityId);
        activityTouchpoint.setUserId(userId);
        activityTouchpoint.setTouchType(touchType);
        activityTouchpointMapper.insert(activityTouchpoint);
        int seq = 0;
        //  发送count条消息
        for (int i = 0; i < count; i++) {
            TouchpointMessage message = new TouchpointMessage();
            message.setSeq(i + 1);
            message.setTouchpointId(activityTouchpoint.getId());
            message.setTouchType(touchType);
            message.setUserId(userId);
            message.setActivityId(activityId);
            SendResult sendResult = touchpointProducer.sendOrderly(message, String.valueOf(userId));
            if (sendResult.getSendStatus() != SendStatus.SEND_OK) {
                //  说明有消息发送失败
                log.error("消息发送状态异常 | traceId={} | msgId={} | status={}", MDC.get("traceId"), sendResult.getMsgId(), sendResult.getSendStatus());

            } else {
                seq++;
            }
            activityTouchpoint.setMsgId(sendResult.getMsgId());
            activityTouchpointMapper.updateById(activityTouchpoint);
        }

        return seq;
    }

    @Override
    public int resendOverdue() {
        return 0;
    }
}
