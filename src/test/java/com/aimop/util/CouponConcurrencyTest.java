package com.aimop.util;

import com.aimop.common.exception.BizException;
import com.aimop.entity.CouponRecord;
import com.aimop.mapper.CouponRecordMapper;
import com.aimop.service.CouponService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
public class CouponConcurrencyTest {

    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private CouponRecordMapper couponRecordMapper;
    @Resource
    private CouponService couponService;

    //  压测的活动
    private static final Long ACTIVITY_ID = 12004L;
    //  剩余券的数量
    private static final String STOCK_KEY = "coupon:stock:{" + ACTIVITY_ID + "}";
    //  已领取的用户信息
    private static final String RECEIVED_KEY = "coupon:received:{" + ACTIVITY_ID + "}";

    //  压测前 要重置库存 清空已领信息 清空db的数据测试记录
    @BeforeEach
    void reset(){
        stringRedisTemplate.opsForValue().set(STOCK_KEY, "10");
        stringRedisTemplate.delete(RECEIVED_KEY);
        couponRecordMapper.delete(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<CouponRecord>()
                        .eq(CouponRecord::getActivityId, ACTIVITY_ID));
    }

    @Test
    @DisplayName("防超卖：100并发抢10张券")
    void testNoOversell() throws InterruptedException {
        //  计数
        AtomicInteger counter = new AtomicInteger(0);
        //  成功次数
        AtomicInteger success = new AtomicInteger(0);
        //  超卖次数
        AtomicInteger soldOut = new AtomicInteger(0);
        //
        AtomicInteger duplicated = new AtomicInteger(0);
        //  错误次数
        AtomicInteger error = new AtomicInteger(0);

        //  开始执行时间
        long start = System.currentTimeMillis();

        ConcurrentTestUtil.concurrentRun(100, () -> {
            // 100 个不同的用户（模拟100 个人）
            long uid = 1000L + counter.getAndIncrement();
            try {
                couponService.receiveCoupon(ACTIVITY_ID, uid);
                success.incrementAndGet();
            } catch (BizException e) {
                if (e.getResultCode().getCode() == 10004) {
                    soldOut.incrementAndGet();          // 库存不足
                } else if (e.getResultCode().getCode() == 10003) {
                    duplicated.incrementAndGet();       // 重复领取
                } else {
                    error.incrementAndGet();
                }
            }
            return null;
        }, 60);
        //  花费时间
        long cost = System.currentTimeMillis() - start;
        //  查出来数据库中的数量
        long dbCount = couponRecordMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<CouponRecord>()
                        .eq(CouponRecord::getActivityId, ACTIVITY_ID));
        System.out.println("=== 防超卖压测结果 ===");
        System.out.println("耗时: " + cost + " ms");
        System.out.println("成功: " + success.get() + " | 未抢到人数: " + soldOut.get()
                + " | 重复: " + duplicated.get() + " | 其他异常: " + error.get());
        System.out.println("DB 记录数: " + dbCount);
        System.out.println("Redis 剩余库存: " + stringRedisTemplate.opsForValue().get(STOCK_KEY));

        // ★ 三个断言
        assertEquals(10, success.get(), "成功数必须等于库存");
        assertEquals(0, duplicated.get(), "不能有重复领取");
        assertEquals(0, error.get(), "不能有其他异常");
        assertEquals(10, dbCount, "DB 记录数必须等于库存");
    }

    @Test
    @DisplayName("幂等：同一个用户并发抢10次，只能领到1张")
    void testIdempotent() throws InterruptedException {

        AtomicInteger success = new AtomicInteger(0);
        AtomicInteger duplicated = new AtomicInteger(0);

        // 同一个用户并发 10 次
        ConcurrentTestUtil.concurrentRun(10, () -> {
            try {
                couponService.receiveCoupon(ACTIVITY_ID, 2001L);
                success.incrementAndGet();
            } catch (BizException e) {
                if (e.getResultCode().getCode() == 10003) duplicated.incrementAndGet();
            }
            return null;
        }, 30);

        System.out.println("成功: " + success.get() + " | 重复拦截: " + duplicated.get());
        assertEquals(1, success.get(), "同一用户只能领1张");
        assertEquals(9, duplicated.get(), "其余9次都应被幂等拦截");
    }


}
