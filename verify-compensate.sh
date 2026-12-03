#!/bin/bash
# M4-D2 定时补偿任务 —— 故障恢复闭环验证
# 场景：MQ 挂掉 → 消息发不出去 → 补偿表落表并退避重试 → MQ 恢复 → 定时任务自动重发成功
set -u
: "${MYSQL_PWD:?请先设置 MYSQL_PWD，再运行本脚本}"
MYSQL_USER="${MYSQL_USER:-root}"
MYSQL_HOST="${MYSQL_HOST:-127.0.0.1}"
DB="${MYSQL_DATABASE:-ai_mop}"
MYSQL="${MYSQL_BIN:-mysql}"
TMP_DIR="${TMPDIR:-/tmp}"
ROCKETMQ_START_BROKER="${ROCKETMQ_START_BROKER:-start-broker.sh}"

q() { "$MYSQL" -h"$MYSQL_HOST" -u"$MYSQL_USER" -D "$DB" -N -B -e "$1" 2>/dev/null; }

echo "############ 步骤0：环境确认 ############"
date '+%H:%M:%S'
netstat -ano 2>/dev/null | grep -E ":9876|:10911" | head -3

echo ""
echo "############ 步骤1：停掉 Broker（模拟 MQ 不可用） ############"
# 从任务列表里拿 broker 的 PID 不可靠，这里按 10911 端口找
BPID=$(netstat -ano 2>/dev/null | grep ":10911" | grep LISTENING | awk '{print $5}' | head -1)
echo "broker PID = $BPID"
taskkill //F //PID "$BPID" 2>&1 | head -2
sleep 5
echo "停掉后 10911 状态："
netstat -ano 2>/dev/null | grep ":10911" | head -2 || echo "  （已停止）"

echo ""
echo "############ 步骤2：插入一条待重发记录（status=0） ############"
# next_retry_time 设为过去时间，保证立即可被定时任务捞起
q "DELETE FROM t_coupon_received_message WHERE coupon_code='TEST_MQ_DOWN';"
q "INSERT INTO t_coupon_received_message
   (coupon_id, activity_id, user_id, coupon_code, receive_time, status, retry_count, next_retry_time)
   VALUES (888, 12004, 2, 'TEST_MQ_DOWN', NOW(), 0, 0, DATE_SUB(NOW(), INTERVAL 1 MINUTE));"
q "SELECT id, coupon_code, status, retry_count, next_retry_time FROM t_coupon_received_message WHERE coupon_code='TEST_MQ_DOWN';"

echo ""
echo "############ 步骤3：等定时任务跑一轮（fixedDelay=30s，观察重试失败+退避） ############"
sleep 75
echo "--- 失败后记录状态（预期：status 仍=0，retry_count=1，next_retry_time 推到 +1 分钟） ---"
q "SELECT id, coupon_code, status, retry_count, next_retry_time FROM t_coupon_received_message WHERE coupon_code='TEST_MQ_DOWN';"

echo ""
echo "############ 步骤4：恢复 Broker ############"
bash "$ROCKETMQ_START_BROKER" > "$TMP_DIR/ai-mop-broker.out" 2>&1 &
sleep 40
netstat -ano 2>/dev/null | grep ":10911" | head -2
grep -E "boot success" "$TMP_DIR/ai-mop-broker.out" | tail -1

echo ""
echo "############ 步骤5：等退避时间到期 + 下一轮定时任务（最长 ~120s） ############"
for i in $(seq 1 12); do
  sleep 15
  ST=$(q "SELECT CONCAT(status,'|',retry_count) FROM t_coupon_received_message WHERE coupon_code='TEST_MQ_DOWN';")
  echo "[$(date '+%H:%M:%S')] 第 $i 次检查 → status|retry_count = $ST"
  if [ "$ST" = "1|2" ] || [ "$ST" = "1|3" ]; then
    echo "  ✅ 补偿成功！"
    break
  fi
done

echo ""
echo "############ 步骤6：最终结果 ############"
q "SELECT id, coupon_id, activity_id, user_id, coupon_code, status, retry_count, next_retry_time, create_time, update_time FROM t_coupon_received_message WHERE coupon_code='TEST_MQ_DOWN';"
