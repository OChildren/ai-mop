package com.aimop.util;

import com.aimop.service.impl.LockDemoService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@SpringBootTest
public class DistributedLockTest {

    private static final String LOCK_KEY = "lock:demo:test";
    //  并发数
    private static final int CONCURRENCY = 10;
    //  持有锁最长时间 TTL
    private static final long LEASE_TIME = 1;
    //  模拟业务持续时间
    private static final long BUSINESS_TIME = 2000;

    @Resource
    LockDemoService lockDemoService;
    @Resource
    StringRedisTemplate stringRedisTemplate;
    @Resource
    RedissonClient redissonClient;

    @BeforeEach
    void reset() {
        //  执行测试前先删除 redis中的锁
        stringRedisTemplate.delete(LOCK_KEY);
        //  同理重置lockDemoService的值
        lockDemoService.reset();
    }

    @Test
    @DisplayName("对比：手写SETNX版 vs Redisson版")
    void compareLockImplementations() throws InterruptedException {
        // ===== 第一组：手写版（TTL 3 秒，业务 5 秒）=====
        AtomicInteger counter = new AtomicInteger(0);
        ConcurrentTestUtil.concurrentRun(CONCURRENCY, () -> {
            lockDemoService.doBusiness(LOCK_KEY, BUSINESS_TIME, LEASE_TIME);
            return null;
        }, 60);
        //
        int manualMax = lockDemoService.getMaxConcurrency();
        System.out.println("=== 手写 SETNX 版：临界区最大并发 = " + manualMax + " ===");
        //  ===== 第二组：Redisson 版 =====
        reset();
        ConcurrentTestUtil.concurrentRun(CONCURRENCY, () -> {
            RLock lock = redissonClient.getLock(LOCK_KEY);
            try {
                // ★ 关键：leaseTime 设 3 秒，模拟手写版的 TTL
                if (lock.tryLock(0, -1, TimeUnit.SECONDS)) {
                    lockDemoService.criticalSection(BUSINESS_TIME);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return null;
        }, 60);

        int redissonMax = lockDemoService.getMaxConcurrency();
        System.out.println("=== Redisson 版：临界区最大并发 = " + redissonMax + " ===");

        // ===== 第三组：Redisson 固定 leaseTime（不启用看门狗）=====
        reset();
        ConcurrentTestUtil.concurrentRun(CONCURRENCY, () -> {
            RLock lock = redissonClient.getLock(LOCK_KEY);
            try {
                // ★ 传了 leaseTime → 【不启用看门狗】
                if (lock.tryLock(5, LEASE_TIME, TimeUnit.SECONDS)) {
                    lockDemoService.criticalSection(BUSINESS_TIME);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return null;
        }, 60);
        int redissonFixedMax = lockDemoService.getMaxConcurrency();

        System.out.println("=== Redisson 版 (未开启看门狗) ：临界区最大并发 = " + redissonFixedMax  + " ===");

    }
}
