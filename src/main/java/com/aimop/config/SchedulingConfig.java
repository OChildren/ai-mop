package com.aimop.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

/**
 * 定时任务线程池配置
 *
 * <p>【为什么必须配】
 * Spring 的 {@code @EnableScheduling} 默认用池大小 = 1 的 TaskScheduler，
 * 日志里那个 {@code scheduling-1} 就是它。当前有三个 @Scheduled 方法：
 * <ul>
 *   <li>MqCompensateTask.resend() —— 每 30 秒（D2 补偿，单轮最坏 300 秒）</li>
 *   <li>MqCompensateTask.clean() —— 每天 03:30</li>
 *   <li>TouchpointTask.resendOverdue() —— 每 30 秒（D4 兜底）</li>
 * </ul>
 * 单线程下，只要 D2 补偿跑得久，D4 兜底就被饿死 —— 而兜底恰恰是"不能停"的那条链路。
 *
 * <p>【为什么并行是安全的】
 * 两个周期任务各自持有独立的 Redisson 分布式锁
 * （{@code lock:mq:compensate} / {@code lock:mq:touchpoint:compensate}），
 * 多线程 / 多实例抢不到锁就直接跳过本轮，不会重复捞同一批数据。
 * 锁在 D2 就加好了，这里只是把线程放开。
 */
@Configuration
public class SchedulingConfig implements SchedulingConfigurer {

    /**
     * 池大小 = 2：正好对应两个高频周期任务各占一条线程。
     * clean() 一天一次，排队等一下无影响。
     */
    private static final int POOL_SIZE = 2;

    @Override
    public void configureTasks(ScheduledTaskRegistrar taskRegistrar) {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(POOL_SIZE);
        //  线程名前缀：日志里从 scheduling-1 变成 mq-scheduled-1/2，一眼看出是不是并行
        scheduler.setThreadNamePrefix("mq-scheduled-");
        //  优雅停机：补偿任务可能正在发消息，别在半路被杀掉
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(30);
        //  被取消的任务及时从队列移除，避免堆积
        scheduler.setRemoveOnCancelPolicy(true);
        scheduler.initialize();
        taskRegistrar.setTaskScheduler(scheduler);
    }
}
