package com.aimop.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

@Configuration
public class AiTaskExecutorConfig {

    @Bean("aiTaskExecutor")
    public ThreadPoolTaskExecutor aiTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(32);
        //  线程池线程名称前缀
        executor.setThreadNamePrefix("ai-task-");
        //  设置拒绝策略为线程池满了后将后续线程降级给提交到线程池的线程去执行
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        // 开启等待线程池任务完成后再关闭应用
        executor.setWaitForTasksToCompleteOnShutdown(true);
        //  设置最大等待时间为 30S
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }


}
