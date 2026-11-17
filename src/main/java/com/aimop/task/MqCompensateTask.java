package com.aimop.task;

import com.aimop.service.MqCompensateService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;


/**
 * 定时任务
 */
@Slf4j
@Component
public class MqCompensateTask {
    /**
     * 分布式锁 key —— 固定，所有实例抢同一把锁
     */
    private static final String LOCK_KEY = "lock:mq:compensate";

    /**
     * 执行间隔（毫秒）
     */
    private static final long FIXED_DELAY = 30_000;

    /**
     * 锁最长持有时间（秒）—— 必须小于 FIXED_DELAY，否则上一轮没跑完下一轮又来了
     */
    private static final long LEASE_TIME = 25;

    @Resource
    private RedissonClient redissonClient;

    @Resource
    private MqCompensateService mqCompensateService;


    /**
     * 定时补偿任务
     */
    @Scheduled(fixedDelay = FIXED_DELAY)
    public void resend() {
        RLock lock = redissonClient.getLock(LOCK_KEY);
        try {
            //  抢不到锁无需等待 交给下个周期的定时任务
            if (!(lock.tryLock(0, LEASE_TIME, TimeUnit.SECONDS))) {
                log.debug("补偿锁被占用，跳过本轮 | traceId={}", MDC.get("traceId"));
                return;
            }
            int success = mqCompensateService.resendPending();
            if (success > 0) {
                log.info("补偿任务完成 | 成功重发={} | traceId={}", success, MDC.get("traceId"));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("补偿任务被中断 | traceId={}", MDC.get("traceId"));
        } catch (Exception e) {
            log.error("补偿任务执行异常 | traceId={}", MDC.get("traceId"), e);
        } finally {
            //  如果当前线程持有锁,需要释放锁
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 清理已完成的历史记录（每天凌晨）
     */
    @Scheduled(cron = "0 30 3 * * ?")
    public void clean() {
        int cleaned = mqCompensateService.cleanFinished(7);
        log.info("清理历史补偿记录 | 条数={}", cleaned);
    }
}
