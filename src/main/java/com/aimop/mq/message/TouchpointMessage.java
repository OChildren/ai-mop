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
}
