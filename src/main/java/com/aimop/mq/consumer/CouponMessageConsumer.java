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
        selectorExpression = MqConstants.TAG_COUPON_RECEIVED,
        /*
         * ★ D2 验证参数（生产环境按业务容忍度设置，测试时才调小）
         *
         * maxReconsumeTimes：消费失败最多重试几次，超过进死信队列
         *   -1 = 不重试，直接进死信
         *    0 = 用 Broker 端配置（当前是 16）
         *   >0 = 客户端控制重试次数
         *   默认 16 次，配合「延迟级别 3+reconsumeTimes」要跑几十分钟才进死信，
         *   所以演示时调成 2，让 1 分钟内就能看到死信。
         *
         * delayLevelWhenNextConsume：重试的延迟级别
         *   -1 = 不重试，直接进死信
         *    0 = Broker 控制（走标准阶梯 1s/5s/10s/30s/1m/2m...）
         *   >0 = 客户端指定延迟级别
         */
        maxReconsumeTimes = 2,
        delayLevelWhenNextConsume = 1
)
public class CouponMessageConsumer implements RocketMQListener<CouponReceivedMessage> {

    /**
     * 失败注入前缀 —— 券码以它开头时故意抛异常，用来验证「消费失败 → 重试 → 死信」
     */
    private static final String FAIL_INJECT_PREFIX = "FAIL_";

    @Override
    public void onMessage(CouponReceivedMessage msg) {
        log.info("收到优惠券领取消息 | userId={} | couponCode={} | receiveTime={}",
                msg.getUserId(), msg.getCouponCode(), msg.getReceiveTime());

        // ★ 失败注入：用于 D2 验证消费失败链路（生产代码请删除）
        if (msg.getCouponCode() != null && msg.getCouponCode().startsWith(FAIL_INJECT_PREFIX)) {
            log.warn("故意抛异常触发消费重试 | couponCode={}", msg.getCouponCode());
            throw new BizException(ResultCode.SYSTEM_ERROR);
        }

        //  模拟发短信的逻辑
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BizException(ResultCode.SYSTEM_ERROR);
        }
    }
}
