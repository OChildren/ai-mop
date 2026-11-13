package com.aimop.mq.consumer;


import com.aimop.common.constant.MqConstants;
import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import com.aimop.mq.message.CouponReceivedMessage;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RocketMQMessageListener(
        topic = MqConstants.TOPIC_COUPON,
        consumerGroup = MqConstants.GROUP_COUPON_NOTIFY,
        selectorExpression = MqConstants.TAG_COUPON_RECEIVED
)
public class CouponMessageConsumer implements RocketMQListener<CouponReceivedMessage> {

    @Override
    public void onMessage(CouponReceivedMessage msg) {
        log.info("收到优惠券领取消息 | userId={} | couponCode={} | receiveTime={}",
                msg.getUserId(), msg.getCouponCode(), msg.getReceiveTime());
        //  模拟发短信的逻辑
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BizException(ResultCode.SYSTEM_ERROR);
        }
    }
}
