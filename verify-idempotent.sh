#!/bin/bash
# M4-D3 幂等消费契约实测
#
# 【契约】
#   1. 收到未处理过的消息     → 通知表新增 1 条，notify_status=0
#   2. 收到已处理过的消息     → 通知表不新增，无异常，正常结束（不重投）
#   3. 收到 20 条同一 couponId → 通知表只有 1 条
#   4. 业务失败                → 幂等记录被删除，消息抛异常触发重投
set -u
: "${MYSQL_PWD:?请先设置 MYSQL_PWD，再运行本脚本}"
MYSQL_USER="${MYSQL_USER:-root}"
MYSQL_HOST="${MYSQL_HOST:-127.0.0.1}"
DB="${MYSQL_DATABASE:-ai_mop}"
MYSQL="${MYSQL_BIN:-mysql}"
APP_HOME="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
LOG="${APP_LOG:-$APP_HOME/logs/ai-mop.log}"

q() { "$MYSQL" -h"$MYSQL_HOST" -u"$MYSQL_USER" -D "$DB" -N -B -e "$1" 2>/dev/null; }
cnt() { q "SELECT COUNT(*) FROM t_coupon_notify_log WHERE coupon_id=$1;"; }
stat() { q "SELECT CONCAT(COUNT(*),'|',IFNULL(MAX(notify_status),-1)) FROM t_coupon_notify_log WHERE coupon_id=$1;"; }

COUPON_ID=9001
echo "############ 清理环境 ############"
q "DELETE FROM t_coupon_notify_log;"
q "DELETE FROM t_coupon_received_message WHERE coupon_id=$COUPON_ID;"
echo "已清理"

echo ""
echo "############ 契约1：未处理过的消息 → 新增1条 status=0 ############"
q "INSERT INTO t_coupon_received_message
   (coupon_id, activity_id, user_id, coupon_code, receive_time, status, retry_count, next_retry_time)
   VALUES ($COUPON_ID, 12004, 2, 'IDEM_OK', NOW(), 0, 0, NOW());"
for i in $(seq 1 12); do sleep 5; [ "$(stat $COUPON_ID | cut -d'|' -f1)" != "0" ] && break; done
echo "  通知表条数|status = $(stat $COUPON_ID)"
echo "  → 期望 1|0"

echo ""
echo "############ 契约2：重复消息 → 不新增、无异常、不重投 ############"
BEFORE=$(grep -ac "IDEM_OK" $LOG 2>/dev/null || echo 0)
q "INSERT INTO t_coupon_received_message
   (coupon_id, activity_id, user_id, coupon_code, receive_time, status, retry_count, next_retry_time)
   VALUES ($COUPON_ID, 12004, 2, 'IDEM_OK', NOW(), 0, 0, NOW());"
sleep 40
AFTER=$(grep -ac "IDEM_OK" $LOG 2>/dev/null || echo 0)
echo "  通知表条数|status = $(stat $COUPON_ID)"
echo "  日志命中: $BEFORE → $AFTER (增加 $((AFTER-BEFORE)) 次，其中1次是'重复消息，跳过')"
echo "  跳过日志条数 = $(grep -ac '重复消息，跳过 | couponId=9001' $LOG 2>/dev/null || echo 0)"
echo "  → 期望 通知表仍 1 条，且日志出现'重复消息，跳过'"

echo ""
echo "############ 契约3：并发20条同一 couponId → 只1条 ############"
q "DELETE FROM t_coupon_notify_log;"
q "DELETE FROM t_coupon_received_message WHERE coupon_id=$COUPON_ID;"
q "INSERT INTO t_coupon_received_message
   (coupon_id, activity_id, user_id, coupon_code, receive_time, status, retry_count, next_retry_time)
   VALUES ($COUPON_ID, 12004, 2, 'IDEM_CONCURRENT', NOW(), 0, 0, NOW());"
# 造 20 条同 couponId 的待发记录（模拟20条重复消息）
q "INSERT INTO t_coupon_received_message
   (coupon_id, activity_id, user_id, coupon_code, receive_time, status, retry_count, next_retry_time)
   SELECT $COUPON_ID, 12004, 2, 'IDEM_CONCURRENT', NOW(), 0, 0, NOW()
   FROM information_schema.columns LIMIT 19;"
echo "  已插入 20 条同 couponId 的待发记录"
echo "  等待定时任务分批发送 + 消费（每批100条，30秒一轮）..."
sleep 70
echo "  通知表条数|status = $(stat $COUPON_ID)"
echo "  发送成功日志数 = $(grep -ac 'IDEM_CONCURRENT' $LOG 2>/dev/null || echo 0)"
echo "  跳过日志数     = $(grep -ac '重复消息，跳过 | couponId=9001' $LOG 2>/dev/null || echo 0)"
echo "  → 期望 通知表 1|0"

echo ""
echo "############ 契约4：业务失败 → 记录被删除 ############"
q "DELETE FROM t_coupon_notify_log;"
q "DELETE FROM t_coupon_received_message WHERE coupon_id=9002;"
q "INSERT INTO t_coupon_received_message
   (coupon_id, activity_id, user_id, coupon_code, receive_time, status, retry_count, next_retry_time)
   VALUES (9002, 12004, 2, 'FAIL_IDEM', NOW(), 0, 0, NOW());"
echo "  已插入 FAIL_IDEM（需先开启 mq.fail-inject.enabled 才能触发失败）"
echo "  当前 fail-inject 配置:"
grep -a -A2 "^mq:" "$APP_HOME/src/main/resources/application.yml" | head -4
sleep 45
echo "  通知表条数 = $(cnt 9002)"
echo "  → 期望 0（失败时记录被删）"

echo ""
echo "############ 最终表数据 ############"
q "SELECT id, coupon_id, coupon_code, notify_status, create_time FROM t_coupon_notify_log;"
