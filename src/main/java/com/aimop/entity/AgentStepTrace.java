package com.aimop.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_agent_trace")
public class AgentStepTrace {

    /**
     * 主键
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    /**
     * 请求链路ID，与响应里 traceId 一致
     */
    private String traceId;
    /**
     * 用户问题（每行冗余，便于按问题检索）
     */
    private String question;
    /**
     * 第几轮模型调用（从1开始）
     */
    private Integer stepNo;
    /**
     * CHAT=模型调用 / TOOL=工具执行
     */
    private String stepType;
    /**
     * 工具名，仅TOOL
     */
    private String toolName;
    /**
     * 模型给的调用id，仅TOOL
     */
    private String toolCallId;
    /**
     * 模型给的原始参数字符串，仅TOOL
     */
    private String arguments;
    /**
     * CHAT=助手文本 / TOOL=工具结果
     */
    private String result;
    /**
     * 输入token，仅CHAT
     */
    private Integer promptTokens;
    /**
     * 输出token，仅CHAT
     */
    private Integer completionTokens;
    /**
     * 本步耗时毫秒
     */
    private Integer costMs;
    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;


}

