package com.aimop.service;

import com.aimop.entity.ActivityTouchpoint;

/**
 * 营销触达服务（D4：延迟消息 + 顺序消息）
 *
 * <p>【业务场景】
 * 活动开始前 N 分钟给已预约用户发提醒（延迟消息）；
 * 活动开始 / 结束时按序发通知（顺序消息）。
 *
 * <p>【设计约束 —— 实现时必须遵守】
 * <ol>
 *   <li><b>先落表，再发消息</b>：D2 的教训 —— 先发后落表，进程崩溃会导致
 *       "触达记录丢失且消息也没发出去"，永远无法补偿。落表在前，至少有数据可追。</li>
 *   <li><b>幂等键是复合键</b>：(activity_id, user_id, touch_type, seq)。
 *       seq 不可省 —— 顺序消息一批 N 条是 N 个独立动作，各自占一行；
 *       少了 seq 会挤成一行，消费端状态一置位，后几条全被幂等误杀。</li>
 *   <li><b>延迟消息是"尽力而为"，落表才是"真实数据源"</b>：
 *       Broker 的延迟消息可能因持久化级别而丢失，所以 plan_time 必须落表，
 *       由定时任务扫描兜底补发。</li>
 * </ol>
 */
public interface TouchpointService {

    /**
     * 预约一次营销触达（落表 + 发送延迟消息）
     *
     * @param touchpoint 触达记录（activityId / userId / touchType / planTime 必填）
     * @param delaySeconds 延迟秒数 —— 消息在 plan_time 时刻才会被 Broker 投递
     * @return 触达记录ID
     */
    Long scheduleTouch(ActivityTouchpoint touchpoint, long delaySeconds);

    /**
     * 顺序发送一批触达消息（同一 hashKey → 进同一队列 → 严格 FIFO 消费）
     *
     * <p>【为什么要顺序】
     * 同一个用户的多条触达必须按业务顺序到达：
     * "即将开始" → "已开始" → "已结束"，乱序了用户体验就崩了。
     *
     * <p>【代价】
     * 顺序 = 牺牲并发。hashKey 决定了并行度：
     * <ul>
     *   <li>hashKey = userId → 同一用户串行，不同用户并行（推荐）</li>
     *   <li>hashKey = activityId → 整个活动串行，并发度极低</li>
     * </ul>
     *
     * @param activityId 活动ID
     * @param userId     用户ID（同时作为顺序的 hashKey）
     * @param touchType  触达类型
     * @param count      发送条数（用 seq 区分，用于观察消费顺序）
     * @return 实际发送条数
     */
    int sendOrderlyBatch(Long activityId, Long userId, String touchType, int count);

    /**
     * 扫描已到计划时刻但仍未触发的记录，补发（兜底）
     *
     * <p>【为什么需要】
     * Broker 侧延迟消息可能丢失（未持久化级别）、也可能因 Broker 停机而丢失。
     * 这张表是真实数据源，定时扫一遍把漏掉的补上 —— 和 D2 的补偿表是同一个思路。
     *
     * @return 本次补发的条数
     */
    int resendOverdue();
}
