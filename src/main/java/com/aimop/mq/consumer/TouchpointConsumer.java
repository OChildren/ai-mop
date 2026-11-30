package com.aimop.mq.consumer;

import com.aimop.common.constant.MqConstants;
import com.aimop.mq.message.TouchpointMessage;
import org.apache.rocketmq.spring.annotation.ConsumeMode;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;

@RocketMQMessageListener(
        topic = MqConstants.TOPIC_TOUCHPOINT,
        consumerGroup = MqConstants.GROUP_TOUCHPOINT,
        selectorExpression = MqConstants.TAG_TOUCHPOINT,
        consumeMode = ConsumeMode.ORDERLY // ★ 顺序消费
)
public class TouchpointConsumer implements RocketMQListener<TouchpointMessage> {

    @Override
    public void onMessage(TouchpointMessage message) {

    }
}
