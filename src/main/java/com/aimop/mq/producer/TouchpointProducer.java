package com.aimop.mq.producer;

import com.aimop.common.constant.MqConstants;
import com.aimop.mq.message.TouchpointMessage;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.slf4j.MDC;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 营销触达生产者（D4）
 */
@Slf4j
@Component
public class TouchpointProducer {

    @Resource
    private RocketMQTemplate rocketMQTemplate;

    /**
     * 发送【延迟消息】
     *
     * <p>【为什么用 syncSendDelayTimeSeconds 而不是 setDelayTimeLevel】
     * <ul>
     *   <li>{@code setDelayTimeLevel} → RocketMQ 4.x 只有 18 个固定级别
     *       （1s 5s 10s 30s 1m 2m...），只能选档，精度和灵活性都受限</li>
     *   <li>{@code syncSendDelayTimeSeconds} → RocketMQ 5.0+ 支持任意秒数。
     *       因为 5.x 换了 TimerWheel 时间轮实现，精度从秒级提到了毫秒级。</li>
     * </ul>
     * ⚠️ 要求 Broker 版本 ≥ 5.0（本地是 5.3.1 ✅）
     *
     * @param msg          触达消息
     * @param delaySeconds 延迟秒数
     * @return 发送结果，失败返回 null
     */
    public SendResult sendDelay(TouchpointMessage msg, long delaySeconds) {
        try {
            fillTraceId(msg);
            Message<TouchpointMessage> message = MessageBuilder.withPayload(msg).build();
            SendResult result = rocketMQTemplate.syncSendDelayTimeSeconds(
                    MqConstants.TOPIC_TOUCHPOINT + ":" + MqConstants.TAG_TOUCHPOINT,
                    message, delaySeconds);
            if (result.getSendStatus() != SendStatus.SEND_OK) {
                log.error("延迟消息发送状态异常 | traceId={} | msgId={} | status={}",
                        MDC.get("traceId"), result.getMsgId(), result.getSendStatus());
                return null;
            }
            log.info("延迟消息发送成功 | traceId={} | msgId={} | delaySeconds={} | status={}",
                    MDC.get("traceId"), result.getMsgId(), delaySeconds, result.getSendStatus());
            return result;
        } catch (Exception e) {
            log.warn("延迟消息发送异常 | traceId={} | touchpointId={} | errorMessage={}",
                    MDC.get("traceId"), msg.getTouchpointId(), e.getMessage(), e);
            return null;
        }
    }

    /**
     * 发送【顺序消息】
     *
     * <p>【hashKey 决定并行度 —— 这是"顺序 = 牺牲并发"的具体体现】
     * <ul>
     *   <li>hashKey = userId → 同一用户的消息进同一队列，严格 FIFO；
     *       不同用户进不同队列，【并行消费】。✅ 推荐</li>
     *   <li>hashKey = activityId → 整个活动的消息挤在一个队列，
     *       吞吐直接降到 1/队列数。❌ 并发度极低</li>
     * </ul>
     *
     * @param msg     触达消息
     * @param hashKey 顺序分组键
     * @return 发送结果，失败返回 null
     */
    public SendResult sendOrderly(TouchpointMessage msg, String hashKey) {
        try {
            fillTraceId(msg);
            Message<TouchpointMessage> message = MessageBuilder.withPayload(msg).build();
            SendResult result = rocketMQTemplate.syncSendOrderly(
                    MqConstants.TOPIC_TOUCHPOINT + ":" + MqConstants.TAG_TOUCHPOINT,
                    message, hashKey);
            if (result.getSendStatus() != SendStatus.SEND_OK) {
                log.error("顺序消息发送状态异常 | traceId={} | msgId={} | status={}",
                        MDC.get("traceId"), result.getMsgId(), result.getSendStatus());
                return null;
            }
            log.info("顺序消息发送成功 | traceId={} | msgId={} | hashKey={} | status={}",
                    MDC.get("traceId"), result.getMsgId(), hashKey, result.getSendStatus());
            return result;
        } catch (Exception e) {
            log.warn("顺序消息发送异常 | traceId={} | touchpointId={} | errorMessage={}",
                    MDC.get("traceId"), msg.getTouchpointId(), e.getMessage(), e);
            return null;
        }
    }

    /**
     * ★ 在【发送前最后一刻】把当前线程的 traceId 写进消息体。
     *
     * <p>【为什么放在 Producer 而不是 Service】
     * 所有发送出口都收敛在这里（延迟 / 顺序 / 兜底补发），统一注入就不会漏；
     * 放 Service 的话，以后新增一个调用方忘了 set，链路就断了。
     *
     * <p>【MDC 里为什么可能没有值】
     * HTTP 请求由 TraceIdFilter 塞值；定时任务由 MqCompensateTask / TouchpointTask
     * 自己生成（如 mq-touchpoint-xxx）。两者都有值，但直接单测或别的入口可能没有，
     * 所以兜底生成一个，保证每条消息都带得上链路标识。
     */
    private void fillTraceId(TouchpointMessage msg) {
        String traceId = MDC.get("traceId");
        if (traceId == null || traceId.isBlank()) {
            traceId = "mq-touchpoint-" + UUID.randomUUID().toString().replace("-", "");
            MDC.put("traceId", traceId);
        }
        msg.setTraceId(traceId);
    }
}
