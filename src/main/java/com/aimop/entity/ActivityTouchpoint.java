package com.aimop.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 营销触达记录（D4：延迟消息 + 顺序消息）
 *
 * <p>【这张表的两个索引】
 * <ul>
 *   <li>{@code uk_activity_user_seq} → 幂等：(activity_id, user_id, touch_type, seq)。
 *       带 seq 是因为顺序消息的每一条都是独立触达动作，各自占一行；
 *       少一列就会让一批顺序消息挤成一行，后几条被幂等误杀。</li>
 *   <li>{@code idx_plan_status} → 定时任务按「计划触发时刻 + 状态」扫描待补发的记录。</li>
 * </ul>
 *
 * <p>【为什么 plan_time 和 send_time 都要落表】
 * <ul>
 *   <li>plan_time = 计划触发时刻（发消息时算出来的）</li>
 *   <li>send_time = 实际发送时刻（消费时回填的）</li>
 * </ul>
 * 两者之差 ≈ 0 就说明【延迟消息精确生效】—— 这是 D4 最重要的验证指标。
 */
@Data
@TableName("t_activity_touchpoint")
public class ActivityTouchpoint implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 活动ID
     */
    private Long activityId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 触达类型 PREPARE=开始前提醒 START=开始通知 END=结束通知
     */
    private String touchType;

    /**
     * 序号 —— 顺序消息每条独立一行（1..N），延迟消息固定为 1。
     * 参与唯一键，是顺序消息幂等粒度的一部分
     */
    private Integer seq;

    /**
     * 计划触发时刻 —— 延迟消息的到期时刻
     */
    private LocalDateTime planTime;

    /**
     * 实际发送时刻 —— 消费时回填
     */
    private LocalDateTime sendTime;

    /**
     * 状态 0=待触发 1=已触发 2=已取消
     */
    private Integer status;

    /**
     * MQ消息ID —— 仅便于排查，不参与幂等
     */
    private String msgId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
