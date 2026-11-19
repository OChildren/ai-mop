package com.aimop.task;

import com.aimop.service.MqCompensateService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;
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

    @Resource
    private RedissonClient redissonClient;

    @Resource
    private MqCompensateService mqCompensateService;


    /**
     * 定时补偿任务
     */
    @Scheduled(fixedDelay = FIXED_DELAY)
    public void resend() {
        /*
         * ★ 定时任务线程不经过 TraceIdFilter（那是 Servlet Filter，只管 HTTP 请求），
         *   所以 MDC 里的 traceId 恒为 null。这里自己生成一个，
         *   否则补偿任务的日志无法和上游请求串起来，排查时断链。
         */
        String traceId = "mq-compensate-" + UUID.randomUUID().toString().replace("-", "");
        MDC.put("traceId", traceId);
        RLock lock = redissonClient.getLock(LOCK_KEY);
        try {
            /*
             * ★ 为什么用 tryLock(0, TimeUnit.SECONDS) 而不是 tryLock(0, 25, TimeUnit.SECONDS)
             *
             *   传了固定 leaseTime → Redisson 不启用看门狗续期（源码 RedissonLock:178
             *   把 internalLockLeaseTime 覆盖成固定值），锁到期就释放，不管任务跑没跑完。
             *
             *   而 resendPending 单轮最坏耗时 = 100条 × 3秒发送超时 = 300 秒，
             *   远超 25 秒 → 锁会在处理中途释放 → 另一实例捞到同一批记录 → 消息重复发送。
             *
             *   不传 leaseTime（重载 tryLock(waitTime, unit)）→ leaseTime=-1
             *   → 启用看门狗自动续期，任务跑多久锁都持有，跑完再释放。
             */
            //  抢不到锁无需等待 交给下个周期的定时任务
            if (!(lock.tryLock(0, TimeUnit.SECONDS))) {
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
            MDC.remove("traceId");
        }
    }

    /**
     * 清理已完成的历史记录（每天凌晨）
     */
    @Scheduled(cron = "0 30 3 * * ?")
    public void clean() {
        String traceId = "mq-clean-" + UUID.randomUUID().toString().replace("-", "");
        MDC.put("traceId", traceId);
        try {
            int cleaned = mqCompensateService.cleanFinished(7);
            log.info("清理历史补偿记录 | 条数={} | traceId={}", cleaned, traceId);
        } finally {
            MDC.remove("traceId");
        }
    }
}
