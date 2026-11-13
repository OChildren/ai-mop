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

@Slf4j
@Component
public class CouponMessageProducer {

    @Resource
    private RocketMQTemplate rocketMQTemplate;
    @Resource
    private CouponMessageRecordMapper couponReceivedMessageTableMapper;

    /**
     * 发送优惠券领取成功消息
     *
     * @param msg 消息内容
     */
    public void sendCouponReceived(CouponReceivedMessage msg) {
        try {
            Message<CouponReceivedMessage> message = MessageBuilder.withPayload(msg)
                    .build();
            SendResult result = rocketMQTemplate.syncSend(
                    MqConstants.TOPIC_COUPON + ":" + MqConstants.TAG_COUPON_RECEIVED,
                    message);
            if (result.getSendStatus() != SendStatus.SEND_OK) {
                log.error("消息发送状态异常 | msgId={} | status={} | body={}",
                        result.getMsgId(), result.getSendStatus(), msg);
                msg.setStatus(0);
                saveCompensate(msg);
            }
        } catch (Exception e) {
            log.warn("消息发送异常,补偿落表 | traceId={} | userId={} | errorMessage={}", MDC.get("traceId"), msg.getUserId(), e.getMessage(), e);
            //  这里也补偿落表
            msg.setStatus(0);
            saveCompensate(msg);
        }

    }

    private void saveCompensate(CouponReceivedMessage msg) {
        CouponMessageRecord couponReceivedMessageTable = new CouponMessageRecord();
        couponReceivedMessageTable.setCouponId(msg.getCouponId());
        couponReceivedMessageTable.setCouponCode(msg.getCouponCode());
        couponReceivedMessageTable.setReceiveTime(msg.getReceiveTime());
        couponReceivedMessageTable.setActivityId(msg.getActivityId());
        couponReceivedMessageTable.setUserId(msg.getUserId());
        couponReceivedMessageTable.setStatus(msg.getStatus());
        couponReceivedMessageTableMapper.insert(couponReceivedMessageTable);
    }
}
