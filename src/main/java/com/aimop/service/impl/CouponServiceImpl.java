package com.aimop.service.impl;

import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import com.aimop.entity.CouponRecord;
import com.aimop.mapper.CouponRecordMapper;
import com.aimop.mq.message.CouponReceivedMessage;
import com.aimop.mq.producer.CouponMessageProducer;
import com.aimop.service.CouponService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.UUID;

@Slf4j
@Service
public class CouponServiceImpl implements CouponService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private CouponRecordMapper couponRecordMapper;
    @Resource
    private CouponMessageProducer couponMessageProducer;


    private static final RedisScript<Long> RECEIVE_SCRIPT =
            RedisScript.of(new ClassPathResource("lua/receive_coupon.lua"), Long.class);

    /**
     * 库存 key 前缀 —— 花括号是 hash tag，保证同 slot
     */
    private static final String STOCK_KEY = "coupon:stock:";
    /**
     * 已领集合 key 前缀
     */
    private static final String RECEIVED_KEY = "coupon:received:";


    @Override
    public void initStock(Long activityId, int totalStock) {
        /*
         * 要求：
         *   ① key = coupon:stock:{activityId}   ← 花括号包住 activityId
         *   ② ★ 幂等：key 已存在就【直接返回】，不覆盖
         *      （否则活动下线又上线，库存被重置 → 已扣减的量丢失 → 超卖）
         *   ③ value 存字符串（Lua 里 GET 出来是 string，要 tonumber）
         *
         * 提示：stringRedisTemplate.opsForValue().set(key, value)
         *       stringRedisTemplate.hasKey(key)
         */
        try {
            //  初始化库存前要先判断 Redis里是否有该key
            Boolean ok = stringRedisTemplate.opsForValue()
                    .setIfAbsent(buildStockKey(activityId), String.valueOf(totalStock));
            if (Boolean.TRUE.equals(ok)) {
                log.info("活动库存初始化成功 | activityId={} | totalStock={}", activityId, totalStock);
            } else {
                log.info("活动库存已存在，跳过初始化 | activityId={}", activityId);
            }

        } catch (Exception e) {
            log.error("初始化库存失败 | traceId={} | activityId={} | errorMessage={}", MDC.get("traceId"), activityId, e.getMessage(), e);
            throw new BizException(ResultCode.SYSTEM_ERROR);
        }
    }

    /**
     * 抢券
     *
     * @param activityId 活动Id
     * @param userId     用户Id
     * @return 券码
     */
    @Override
    public String receiveCoupon(Long activityId, Long userId) {
        /*
         * 步骤：
         *
         * ① 拼两个 key
         *    stockKey    = "coupon:stock:" + activityId
         *    receivedKey = "coupon:received:" + activityId
         *
         * ② 执行 Lua 脚本
         *    Long result = stringRedisTemplate.execute(
         *            RECEIVE_SCRIPT,
         *            Arrays.asList(stockKey, receivedKey),
         *            String.valueOf(userId));
         *
         *    ★ 注意 execute 的参数顺序：
         *      第1个 = 脚本
         *      第2个 = KEYS 数组
         *      后面 = ARGV（可以有多个）
         *
         * ③ 按返回值分支
         *    result == 1 → 库存不足 → BizException(ResultCode.COUPON_SOLD_OUT)
         *    result == 2 → 重复领取 → BizException(ResultCode.COUPON_ALREADY_RECEIVED)
         *    result == 0 → 成功，继续往下
         *
         * ④ 生成券码 + 落库
         *    CouponRecord record = new CouponRecord();
         *    record.setActivityId(activityId);
         *    record.setUserId(userId);
         *    record.setCouponCode(生成券码);
         *    record.setStatus(0);                    // 未使用
         *    record.setReceiveTime(LocalDateTime.now());
         *    couponRecordMapper.insert(record);
         *
         * ⑤ ★ 落库失败要回滚 Redis
         *    catch 里：
         *      stringRedisTemplate.opsForValue().increment(stockKey, 1);      // 补回库存
         *      stringRedisTemplate.opsForSet().remove(receivedKey, userId);  // 移除已领标记
         *      然后抛 BizException(SYSTEM_ERROR)
         *    （用户重试就能正常领 —— 因为是免费领券，没有不可逆副作用）
         *
         * ⑥ 返回券码
         */

        //  拼接key
        String stockKey = buildStockKey(activityId);
        String receivedKey = buildReceivedKey(activityId);
        //  执行lua脚本
        long result = stringRedisTemplate.execute(
                RECEIVE_SCRIPT,
                Arrays.asList(stockKey, receivedKey),
                String.valueOf(userId));
        /*
         * result结果有三种
         * 0=成功  1=库存不足  2=重复领取
         */
        if (1 == result) {
            throw new BizException(ResultCode.COUPON_SOLD_OUT);
        } else if (2 == result) {
            throw new BizException(ResultCode.COUPON_ALREADY_RECEIVED);
        }
        //  抢券成功 落表
        CouponRecord couponRecord = new CouponRecord();
        //  用户
        couponRecord.setUserId(userId);
        couponRecord.setActivityId(activityId);
        //  未使用
        couponRecord.setStatus(0);
        //  领取时间 当前时间
        LocalDateTime now = LocalDateTime.now();
        couponRecord.setReceiveTime(now);
        //  券码
        String s = generateCouponCode();
        couponRecord.setCouponCode(s);
        try {
            couponRecordMapper.insert(couponRecord);
        } catch (Exception e) {
            log.error("落表异常 | traceId={} | errorMessage={}", MDC.get("traceId"), e.getMessage(), e);
            //  如果落表出现异常 需要同步回滚Redis中已扣减的库存 和 删除标记的已领取记录
            stringRedisTemplate.opsForValue().increment(stockKey, 1);
            stringRedisTemplate.opsForSet().remove(receivedKey, String.valueOf(userId));
            throw new BizException(ResultCode.SYSTEM_ERROR);
        }
        //  这里要新加 优惠券领取成功之后 调用消息模拟发送通知短信
        CouponReceivedMessage couponReceivedMessage = new CouponReceivedMessage();
        //  券码ID
        couponReceivedMessage.setCouponId(couponRecord.getId());
        //  活动Id
        couponReceivedMessage.setActivityId(activityId);
        //  用户Id
        couponReceivedMessage.setUserId(userId);
        //  券码
        couponReceivedMessage.setCouponCode(s);
        //  领取时间
        couponReceivedMessage.setReceiveTime(now);

        couponMessageProducer.sendCouponReceived(couponReceivedMessage);
        return s;
    }

    private String buildStockKey(Long activityId) {
        return "coupon:stock:{" + activityId + "}";
    }

    private String buildReceivedKey(Long activityId) {
        return "coupon:received:{" + activityId + "}";
    }


    private String generateCouponCode() {
        return UUID.randomUUID().toString().replace("-", "");
    }

}
