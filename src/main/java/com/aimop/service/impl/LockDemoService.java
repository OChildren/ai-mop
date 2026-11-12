package com.aimop.service.impl;

import com.aimop.util.RedisLockUtil;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class LockDemoService {


    @Resource
    RedisLockUtil redisLockUtil;

    /**
     * 当前临界区内的并发数 —— 观测锁是否真的生效的探针
     */
    private final AtomicInteger currentConcurrency = new AtomicInteger(0);

    /**
     * 历史最大并发数 —— 锁失效时它会 > 1
     */
    private final AtomicInteger maxConcurrency = new AtomicInteger(0);


    public boolean doBusiness(String lockKey, long sleepMillis, long leaseTime) throws InterruptedException {
        if (redisLockUtil.tryLock(lockKey, 5L, leaseTime, TimeUnit.SECONDS)) {
            int now = currentConcurrency.incrementAndGet();
            maxConcurrency.updateAndGet(max -> Math.max(max, now));
            boolean unlockResult = false;
            try {
                Thread.sleep(sleepMillis);
            } finally {
                currentConcurrency.decrementAndGet();
                unlockResult = redisLockUtil.unlock(lockKey);
            }
            return unlockResult;
        }
        return false;
    }

    /**
     * 临界区的业务逻辑（两种锁共用）
     */
    public void criticalSection(long sleepMillis) throws InterruptedException {
        int now = currentConcurrency.incrementAndGet();
        maxConcurrency.updateAndGet(max -> Math.max(max, now));
        try {
            Thread.sleep(sleepMillis);
        } finally {
            currentConcurrency.decrementAndGet();
        }
    }

    public int getMaxConcurrency() {
        return maxConcurrency.get();
    }

    public void reset() {
        currentConcurrency.set(0);
        maxConcurrency.set(0);
    }


}
