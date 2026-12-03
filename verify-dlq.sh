#!/bin/bash
# M4-D2 补充验证：消费失败 → 重试 → 死信队列（%DLQ%）
#
# 【验证目标】
#   D2 计划的第 3 环「MQ → 消费者」：消息到了 Broker，但消费端失败会怎样？
#   期望：消费失败 → RocketMQ 自动重试 N 次 → 超过上限进死信队列
#
# 【关键机制（源码已确认）】
#   DefaultRocketMQListenerContainer.consumeMessage()
#     捕获异常 → context.setDelayLevelWhenNextConsume(delayLevelWhenNextConsume)
#             → return ConsumeConcurrentlyStatus.RECONSUME_LATER
#   ConsumeMessageConcurrentlyService.sendMessageBack()
#     → defaultMQPushConsumerImpl.sendMessageBack(msg, delayLevel, mq)
#   Broker 侧：reconsumeTimes 超过 maxReconsumeTimes → 投到 %DLQ%<consumerGroup>
#     死信 topic 名 = MixAll.getDLQTopic(group) = "%DLQ%" + group
#
# 【为什么能快速看到死信】
#   默认 maxReconsumeTimes=16，延迟级别按 3+reconsumeTimes 递增
#   （1s 5s 10s 30s 1m 2m ...），跑满 16 次要几十分钟。
#   → 所以在 @RocketMQMessageListener 上把 maxReconsumeTimes 调小（测试用 2），
#     并把 delayLevelWhenNextConsume 设为最小，让重试快速发生。
#   ⚠️ 这两个参数只在测试/演示时调小，生产要按业务容忍度设置。

set -u
: "${JAVA_HOME:?请先设置 JAVA_HOME（JDK 17）}"
: "${ROCKETMQ_HOME:?请先设置 ROCKETMQ_HOME（RocketMQ 安装目录）}"
: "${MYSQL_PWD:?请先设置 MYSQL_PWD，再运行本脚本}"
MYSQL_USER="${MYSQL_USER:-root}"
MYSQL_HOST="${MYSQL_HOST:-127.0.0.1}"
DB="${MYSQL_DATABASE:-ai_mop}"
MYSQL="${MYSQL_BIN:-mysql}"
APP_HOME="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
LOG="${APP_LOG:-$APP_HOME/logs/ai-mop.log}"
GROUP=coupon_notify_group
DLQ_TOPIC="%DLQ%coupon_notify_group"

q() { "$MYSQL" -h"$MYSQL_HOST" -u"$MYSQL_USER" -D "$DB" -N -B -e "$1" 2>/dev/null; }
mq() { (cd "$ROCKETMQ_HOME" && "$JAVA_HOME/bin/java" -cp "conf;lib/*" org.apache.rocketmq.tools.command.MQAdminStartup "$@" 2>&1); }

echo "############ 步骤 0：环境确认 ############"
date '+%H:%M:%S'
netstat -ano 2>/dev/null | grep -E ":9876|:10911" | grep LISTENING

echo ""
echo "############ 步骤 1：查看消费组的重试上限 ############"
mq updateSubGroup -n 127.0.0.1:9876 -g $GROUP -c DefaultCluster 2>&1 | grep -aE "retryMaxTimes|consumeEnable" | head -3

echo ""
echo "############ 步骤 2：发一条必定消费失败的消息 ############"
echo "   CouponMessageConsumer 里 couponCode 以 FAIL 开头会抛异常 → 触发 RECONSUME_LATER"
# 直接往 topic 发消息，tag = received
q "DELETE FROM t_coupon_received_message WHERE coupon_code='FAIL_DLQ_TEST';"
# 用 producer 发消息：借补偿表走一次正常发送路径（status=0 会被定时任务捞起重发）
q "INSERT INTO t_coupon_received_message
   (coupon_id, activity_id, user_id, coupon_code, receive_time, status, retry_count, next_retry_time)
   VALUES (777, 12004, 2, 'FAIL_DLQ_TEST', NOW(), 0, 0, NOW());"
echo "已插入待发记录，等定时任务发出（最多 30 秒）..."

for i in $(seq 1 12); do
  sleep 5
  if grep -aq "FAIL_DLQ_TEST" $LOG 2>/dev/null; then
    echo "  → 消息已发出，等待消费失败重试..."
    break
  fi
done

echo ""
echo "############ 步骤 3：观察重试过程（reconsumeTimes 递增） ############"
for i in $(seq 1 24); do
  sleep 5
  N=$(grep -ac "FAIL_DLQ_TEST" $LOG 2>/dev/null || echo 0)
  RT=$(grep -a "FAIL_DLQ_TEST" $LOG 2>/dev/null | grep -aoE "reconsumeTimes:[0-9]+" | tail -1)
  DL=$(grep -a "DLQ\|dead" $LOG 2>/dev/null | grep -ac "FAIL_DLQ_TEST" || echo 0)
  echo "[$(date '+%H:%M:%S')] 消费日志命中 ${N} 次 | 最近 ${RT:-无} | 死信命中 ${DL}"
  if [ "$DL" -gt 0 ] 2>/dev/null; then echo "  ✅ 已进入死信队列"; break; fi
done

echo ""
echo "############ 步骤 4：查死信队列 ############"
echo "--- 4.1 死信 topic 状态 ---"
mq topicStatus -n 127.0.0.1:9876 -t "$DLQ_TOPIC" 2>&1 | grep -aE "Broker Name|broker-a|QID" | head -6
echo "--- 4.2 死信队列里的消息 ---"
mq printMsgByQueue -n 127.0.0.1:9876 -a broker-a -i 0 -t "$DLQ_TOPIC" -p true -d true 2>&1 | grep -aE "Topic|msgId|body|FAIL_DLQ_TEST|reconsumeTimes" | head -12

echo ""
echo "############ 步骤 5：清理 ############"
q "DELETE FROM t_coupon_received_message WHERE coupon_code='FAIL_DLQ_TEST';"
echo "已清理测试记录"
