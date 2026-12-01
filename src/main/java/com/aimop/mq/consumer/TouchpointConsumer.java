package com.aimop.mq.consumer;

import com.aimop.common.constant.MqConstants;
import com.aimop.mapper.ActivityTouchpointMapper;
import com.aimop.mq.message.TouchpointMessage;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.ConsumeMode;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Component
@RocketMQMessageListener(
        topic = MqConstants.TOPIC_TOUCHPOINT,
        consumerGroup = MqConstants.GROUP_TOUCHPOINT,
        selectorExpression = MqConstants.TAG_TOUCHPOINT,
        consumeMode = ConsumeMode.ORDERLY // ★ 顺序消费
)
public class TouchpointConsumer implements RocketMQListener<TouchpointMessage> {

    @Resource
    private ActivityTouchpointMapper activityTouchpointMapper;

    @Override
    public void onMessage(TouchpointMessage message) {
        /*
         * ★ 链路标识必须【显式从消息里取出来】放回 MDC。
         *   MDC 底层是 ThreadLocal，HTTP 过滤器塞的值跨线程/跨进程不会自动传递；
         *   消息在 Broker 落过盘，再由消费线程池的另一个线程取出，ThreadLocal 早就没了。
         *   这就是分布式链路追踪的基本规则：上下文要跟着数据序列化走。
         */
        String traceId = message.getTraceId();
        if (traceId == null || traceId.isBlank()) {
            //  兼容改造前已投递但还没消费的旧消息
            traceId = "mq-touchpoint-" + UUID.randomUUID().toString().replace("-", "");
        }
        MDC.put("traceId", traceId);

        try {
            LocalDateTime sendTime = LocalDateTime.now();
            int rows = activityTouchpointMapper.markSent(message.getTouchpointId(), sendTime);
            if (rows == 0) {
                //  重复消息
                log.info("重复消息 | traceId={} | touchpointId={} | seq={}",
                        MDC.get("traceId"), message.getTouchpointId(), message.getSeq());
                return;
            }
            if (rows == 1) {
                //  首次消费成功
                log.info("首次消费成功 | traceId={} | seq={} | touchType={} | planTime={} | sendTime={}",
                        MDC.get("traceId"), message.getSeq(), message.getTouchType(),
                        message.getPlanTime(), sendTime);
                //  发短信的逻辑

            }
        } finally {
            /*
             * ★ 消费线程是线程池复用的，用完必须清掉。
             *   不清的话，上一条消息的 traceId 会残留到下一条，日志串链全乱。
             *   和 D3 里"复用线程别乱打中断标志"是同一类问题。
             *   finally 保证 rows==0 提前 return 时也会执行。
             */
            MDC.remove("traceId");
        }
    }
}
