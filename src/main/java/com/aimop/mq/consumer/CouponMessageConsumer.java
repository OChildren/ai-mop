package com.aimop.mq.consumer;


import com.aimop.common.constant.MqConstants;
import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import com.aimop.entity.CouponNotifyLog;
import com.aimop.mapper.CouponNotifyLogMapper;
import com.aimop.mq.message.CouponReceivedMessage;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RocketMQMessageListener(
        topic = MqConstants.TOPIC_COUPON,
        consumerGroup = MqConstants.GROUP_COUPON_NOTIFY,
        selectorExpression = MqConstants.TAG_COUPON_RECEIVED
        /*
         * ★ 关于重试参数（maxReconsumeTimes / delayLevelWhenNextConsume）
         *
         * 这里【故意不写】，用 RocketMQ 的默认值：
         *   maxReconsumeTimes 默认 -1 → 实际取 Broker 端消费组配置（当前 16 次）
         *   delayLevelWhenNextConsume 默认 0 → Broker 控制重试延迟阶梯
         *
         * 【为什么默认值就够】
         * 消费失败会自动重试，超过上限进死信队列（%DLQ%coupon_notify_group），
         * 这是 RocketMQ 内置能力，不需要业务代码干预。
         * D2 已实测验证过这条链路（3 次重试后进死信）。
         *
         * 【什么时候才需要调】
         *   - 业务明确要求"最多重试 N 次" → 设 maxReconsumeTimes = N
         *   - 想让重试立刻发生（如测试） → 设 delayLevelWhenNextConsume = 1
         * 生产环境按业务容忍度设置，不建议照抄测试值。
         */
)
public class CouponMessageConsumer implements RocketMQListener<CouponReceivedMessage> {

    /**
     * 失败注入开关 —— 仅用于验证「消费失败 → 重试 → 死信」链路
     * <p>
     * 【为什么做成配置开关而不是写死代码】
     * 失败注入是测试手段，不该留在生产代码里硬编码。
     * 用配置控制后：默认关闭 → 生产行为不受影响；开启 → 一条配置即可复现故障。
     */
    @Value("${mq.fail-inject.enabled:false}")
    private boolean failInjectEnabled;

    /**
     * 失败注入前缀 —— 券码以它开头时故意抛异常
     */
    private static final String FAIL_INJECT_PREFIX = "FAIL_";

    @Resource
    private CouponNotifyLogMapper couponNotifyLogMapper;

    @Override
    public void onMessage(CouponReceivedMessage msg) {
        log.info("收到优惠券领取消息 | userId={} | couponCode={} | receiveTime={}",
                msg.getUserId(), msg.getCouponCode(), msg.getReceiveTime());

        //  插入幂等条件
        CouponNotifyLog notifyLog = new CouponNotifyLog();
        notifyLog.setCouponId(msg.getCouponId());
        notifyLog.setUserId(msg.getUserId());
        notifyLog.setCouponCode(msg.getCouponCode());
        notifyLog.setNotifyStatus(1);   // 1=处理中
        try {
            couponNotifyLogMapper.insert(notifyLog);
        } catch (DuplicateKeyException e) {
            // ★ 重复消息：已经处理过，直接正常返回（不要抛异常，否则会被反复重投）
            log.info("重复消息，跳过 | couponId={}", msg.getCouponId());
            return;
        }
        //  执行业务逻辑 模拟发短信的逻辑
        try {
            sendSms(msg);
        } catch (Exception e) {
            //  当业务失败时要删除幂等记录 而且要先删除 再 抛异常
            couponNotifyLogMapper.deleteById(notifyLog.getId());
            //  只有【真的是被中断】才恢复中断标志
            //  catch 的是 Exception，可能是网络超时/服务异常/业务校验失败，
            //  这些和中断无关，无条件 interrupt() 会给复用的消费线程打上中断标记，
            //  残留到下一次任务，导致后续阻塞操作（sleep/take）立刻抛 InterruptedException。
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new BizException(ResultCode.SYSTEM_ERROR);
        }
        //  业务成功的话 要更新幂等记录的状态
        notifyLog.setNotifyStatus(0);
        couponNotifyLogMapper.updateById(notifyLog);
    }

    void sendSms(CouponReceivedMessage msg) {
        //  失败注入：仅在配置开启时生效，用于验证消费失败链路
        if (failInjectEnabled && msg.getCouponCode() != null
                && msg.getCouponCode().startsWith(FAIL_INJECT_PREFIX)) {
            log.warn("失败注入：故意抛异常触发消费重试 | couponCode={}", msg.getCouponCode());
            throw new BizException(ResultCode.SYSTEM_ERROR);
        }
        try{
            Thread.sleep(500);
        }catch (InterruptedException e){
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();   // ★ 只有真被中断才恢复标志
            }
            throw new BizException(ResultCode.SYSTEM_ERROR);
        }
    }
}
