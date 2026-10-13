package com.aimop.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Redisson 客户端配置（单机模式）
 *
 * <p>【面试要点 1】为什么用 Redisson 而不是自己写 Redis 分布式锁？
 * <ul>
 *   <li>手写要处理四件事：锁原子加锁、锁超时释放、锁值校验、Lua 原子释放 —— 少一个就是线上事故</li>
 *   <li>Redisson 内置看门狗（watchdog）：默认 30 秒超时，
 *       持有者未显式释放时自动续期到 30 秒，每 1/3 时间续一次</li>
 *   <li>额外提供 RLock（可重入锁）、RReadWriteLock（读写锁）、
 *       RRateLimiter（令牌桶限流器）、RTopic（发布订阅）</li>
 * </ul>
 *
 * <p>【面试要点 2】Spring Boot 3 里 Lettuce 和 Jedis 的区别？
 * <ul>
 *   <li>Lettuce（默认）：基于 Netty，<b>连接是线程安全的</b>，
 *       JVM 级共享一个连接并自动加锁，支持异步 API 与响应式 —— 推荐</li>
 *   <li>Jedis：<b>连接非线程安全</b>，多线程下必须额外做连接池管理，容易出现连接错乱</li>
 * </ul>
 *
 * <p>【面试要点 3】Redisson 的看门狗为什么要「续期到 30 秒」而不是「续期到永不超时」？
 * <ul>
 *   <li>如果真永不过期，一旦客户端宕机、网络分区，锁就永远释放不掉 → 死锁，整个系统卡死</li>
 *   <li>续期设计保证：进程活着就一直持锁，进程死了最多 30 秒后自动释放</li>
 * </ul>
 */
@Configuration
public class RedissonConfig {

    @Value("${spring.data.redis.host}")
    private String host;

    @Value("${spring.data.redis.port}")
    private int port;

    @Bean(destroyMethod = "shutdown")
    public RedissonClient redissonClient() {
        Config config = new Config();
        config.useSingleServer()
                .setAddress("redis://" + host + ":" + port)
                // 连接池大小，与 Lettuce 保持一致
                .setConnectionPoolSize(20)
                .setConnectionMinimumIdleSize(5)
                .setIdleConnectionTimeout(Duration.ofMinutes(1))
                .setConnectTimeout(Duration.ofSeconds(3))
                .setTimeout(Duration.ofSeconds(3))
                // 锁看门狗超时时间（默认 30000ms）
                .setLockWatchdogTimeout(30000);
        return Redisson.create(config);
    }
}
