package com.aimop.mq.producer;

import com.aimop.common.constant.MqConstants;
import com.aimop.entity.CouponMessageRecord;
import com.aimop.mapper.CouponMessageRecordMapper;
import com.aimop.mq.message.CouponReceivedMessage;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.slf4j.MDC;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
public class CouponMessageProducer {

    @Resource
    private RocketMQTemplate rocketMQTemplate;
    @Resource
    private CouponMessageRecordMapper couponMessageRecordMapper;

    /**
     * 发送优惠券领取成功消息
     *
     * @param msg 消息内容
     */
    public void sendCouponReceived(CouponReceivedMessage msg) {
        if (!trySend(msg)) {
            saveCompensate(msg);
        }

    }

    /**
     * 新增 trySend 方法,该方法只负责发送,适用于首次发送失败后的重试场景
     */
    public boolean trySend(CouponReceivedMessage msg) {
        try {
            Message<CouponReceivedMessage> message = MessageBuilder.withPayload(msg).build();
            SendResult result = rocketMQTemplate.syncSend(
                    MqConstants.TOPIC_COUPON + ":" + MqConstants.TAG_COUPON_RECEIVED,
                    message);
            if (result.getSendStatus() != SendStatus.SEND_OK) {
                log.error("消息发送状态异常 | traceId={} | msgId={} | status={}", MDC.get("traceId"), result.getMsgId(), result.getSendStatus());
                return false;
            }
            log.info("消息发送成功 | traceId={} | msgId={} | status={}", MDC.get("traceId"), result.getMsgId(), result.getSendStatus());
            return true;
        } catch (Exception e) {
            log.warn("消息发送异常 | traceId={} | userId={} | errorMessage={}", MDC.get("traceId"), msg.getUserId(), e.getMessage(), e);
            return false;
        }
    }

    private void saveCompensate(CouponReceivedMessage msg) {
        CouponMessageRecord record = new CouponMessageRecord();
        record.setCouponId(msg.getCouponId());
        record.setCouponCode(msg.getCouponCode());
        record.setReceiveTime(msg.getReceiveTime());
        record.setActivityId(msg.getActivityId());
        record.setUserId(msg.getUserId());
        record.setStatus(0);
        //  显式赋初值，不依赖 DB 的 DEFAULT 0（insert-strategy=not_null 时 null 字段不参与 insert）
        record.setRetryCount(0);
        record.setNextRetryTime(LocalDateTime.now());
        couponMessageRecordMapper.insert(record);
    }
}
