package com.aimop.task;

import com.aimop.service.TouchpointService;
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
 * 营销触达兜底补偿任务（D4）
 *
 * <p>【为什么需要】
 * 延迟消息由 Broker 用时间轮持有，跨度可能是几小时甚至几天。
 * 这期间 Broker 重启、磁盘未刷盘都可能让消息丢失，而业务侧毫不知情。
 * t_activity_touchpoint 是真实数据源，定时扫一遍把到点未触发的补上 —— 和 D2 补偿表同一思路。
 */
@Slf4j
@Component
public class TouchpointTask {

    /**
     * 独立于 D2 补偿任务的锁 key，两把锁互不干扰
     */
    private static final String LOCK_KEY = "lock:mq:touchpoint:compensate";

    private static final long FIXED_DELAY = 30_000;

    @Resource
    private RedissonClient redissonClient;

    @Resource
    private TouchpointService touchpointService;

    @Scheduled(fixedDelay = FIXED_DELAY)
    public void resendOverdue() {
        /*
         * 定时任务线程不经过 TraceIdFilter（Servlet Filter 只管 HTTP 请求），
         * MDC 里恒为 null，必须自己生成，否则日志断链。
         */
        String traceId = "mq-touchpoint-" + UUID.randomUUID().toString().replace("-", "");
        MDC.put("traceId", traceId);
        RLock lock = redissonClient.getLock(LOCK_KEY);
        try {
            /*
             * ★ 不传 leaseTime → 启用 Redisson 看门狗自动续期。
             *   传固定 leaseTime 会让锁中途到期释放，多实例会捞到同一批记录重复补发。
             *   和 MqCompensateTask 保持同一套写法。
             */
            if (!lock.tryLock(0, TimeUnit.SECONDS)) {
                log.debug("触达补偿锁被占用，跳过本轮 | traceId={}", traceId);
                return;
            }
            int sent = touchpointService.resendOverdue();
            if (sent > 0) {
                log.info("触达兜底补发完成 | 补发条数={} | traceId={}", sent, traceId);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("触达补偿任务被中断 | traceId={}", traceId);
        } catch (Exception e) {
            log.error("触达补偿任务执行异常 | traceId={}", traceId, e);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
            MDC.remove("traceId");
        }
    }
}
