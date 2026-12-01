package com.aimop.mq.message;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 营销触达消息体（D4）
 *
 * <p>【为什么要单独的 seq 字段】
 * 顺序消息的验证依赖 seq —— 消费时把 seq 打进日志，
 * 只要日志里的 seq 是 1→2→3→4→5 严格递增，就证明顺序生效了。
 */
@Data
public class TouchpointMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 触达记录ID —— 消费端用它回填 send_time 和 status
     */
    private Long touchpointId;

    /**
     * 活动ID
     */
    private Long activityId;

    /**
     * 用户ID —— 同时是顺序消息的 hashKey
     */
    private Long userId;

    /**
     * 触达类型 PREPARE/START/END
     */
    private String touchType;

    /**
     * 序号 —— 用于观察消费顺序
     */
    private Integer seq;

    /**
     * 计划触发时刻
     */
    private LocalDateTime planTime;

    /**
     * 消息下发时刻
     */
    private LocalDateTime sendTime;

    /**
     * 链路标识 —— 由 Producer 从 MDC 取出写入，Consumer 取出后放回 MDC。
     *
     * <p>【为什么放在消息体里】
     * MDC 是 ThreadLocal，跨线程/跨进程不会自动传递。消息经过 Broker 落盘，
     * 再由消费线程池的另一个线程取出，HTTP 侧的 traceId 早就丢了。
     * 链路上下文必须【序列化跟着数据走】，不能依赖线程本地变量。
     *
     * <p>【为什么不用消息头】
     * 当前是 RocketMQListener&lt;TouchpointMessage&gt;，容器只把 body 反序列化成对象，
     * 拿不到消息头；换成 MessageExt 得自己解析 JSON、处理 LocalDateTime，代价大得多。
     */
    private String traceId;
}
