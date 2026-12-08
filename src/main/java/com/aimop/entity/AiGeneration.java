package com.aimop.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 生成任务记录
 */
@Data
@TableName("t_ai_generation")
public class AiGeneration {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    /**
     * 任务编号
     */
    private String taskNo;
    /**
     * 用户编码
     */
    private Long userId;
    /**
     * 业务类型 copywriting/rag/agent
     */
    private String bizType;
    /**
     * 模型名称
     */
    private String modelName;
    /**
     * 输入提示词
     */
    private String promptText;
    /**
     * 生成内容
     */
    private String content;
    /**
     * 输入token数
     */
    private Integer promptTokens;
    /**
     * 总token数
     */
    private Integer totalTokens;
    /**
     * 成本（百万分之一元，便于整数存储）
     */
    private Long costMicros;
    /**
     * 任务状态 0=待执行 1=执行中 2=执行成功 3=执行失败
     */
    private Integer status;
    /**
     * 异常信息 失败原因
     */
    private String errorMsg;
    /**
     * 耗时 ms
     */
    private Integer durationMs;
    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
