package com.aimop.util;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

@Slf4j
public class ConcurrentTestUtil {

    private ConcurrentTestUtil() {
    }

    @Resource
    private JdbcTemplate jdbcTemplate;

    /**
     * 并发执行同一个任务
     *
     * @param concurrency     并发数
     * @param task            每个线程执行的任务
     * @param timeoutSeconds  总超时（秒）
     */
    public static <T> List<T> concurrentRun(int concurrency, Callable<T> task, int timeoutSeconds) throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(concurrency);
        CountDownLatch startSignal = new CountDownLatch(1);          // ★ 起跑门
        CountDownLatch endSignal = new CountDownLatch(concurrency);   // ★ 终点门
        List<Future<T>> futures = new ArrayList<>();

        for (int i = 0; i < concurrency; i++) {
            futures.add(executor.submit(() -> {
                /*
                 * 要求：所有线程在这里【等起跑门】，门开后同时冲出去
                 * 提示：startSignal.await()
                 *
                 * 【为什么必须有这道门】
                 * 不 await 的话，第一个线程可能在你还在提交其他线程时就把任务跑完了
                 * → 根本没有并发 → 击穿复现不出来
                 */
                try {
                    startSignal.await();
                    return task.call();                // 干活
                } finally {
                    endSignal.countDown();             // ★ 通知"我干完了"
                }
            }));
        }
        /*
         * 要求：
         *   ① 打开起跑门（countDown）
         *   ② 等所有线程结束（带超时，别死等）
         *   ③ 收集每个 Future 的结果
         *   ④ 关闭线程池
         *
         * 提示：executor.countDown() / endSignal.await(timeout, unit)
         *       future.get() / executor.shutdown()
         */
        // ③ 打开起跑门 —— 100 个线程同时冲出去
        startSignal.countDown();

        // ④ 等所有线程做完（带超时，别死等）
        endSignal.await(timeoutSeconds, TimeUnit.SECONDS);

        // ⑤ 收集每个线程的返回值
        List<T> results = new ArrayList<>();
        for (Future<T> future : futures) {
            try {
                results.add(future.get());
            } catch (Exception e) {
                results.add(null);
            }
        }
        // ⑥ 关线程池
        executor.shutdown();
        return results;
    }

    @Test
    void testConcurrentReallyWorks() throws Exception {
        long start = System.currentTimeMillis();

        ConcurrentTestUtil.concurrentRun(100, () -> {
            try {
                Thread.sleep(1000);      // 每个线程睡 1 秒
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return 1;
        }, 10);

        long cost = System.currentTimeMillis() - start;
        System.out.println("总耗时: " + cost + " ms");
    }

    /**
     * 读 MySQL 的 Com_select 计数器（只统计 SELECT 语句）
     *
     * <p>【为什么不用 Questions】
     * Questions 统计所有语句，包括连接握手的 SET/PING 等连接级命令，
     * 而且是全局的 —— DataGrip 等客户端的任何查询都会让它涨。
     * Com_select 只统计 SELECT，噪声小得多。
     */
    private long comSelect() {
        Map<String, Object> result = jdbcTemplate.queryForMap("SHOW GLOBAL STATUS LIKE 'Com_select'");
        return Long.parseLong(String.valueOf(result.get("Value")));
    }


}
