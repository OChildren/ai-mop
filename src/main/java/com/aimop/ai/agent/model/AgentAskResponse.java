package com.aimop.ai.agent.model;

import java.util.List;

public record AgentAskResponse(
        String answer,
        //  本轮实际执行了哪些工具（排查/演示用）
        List<ToolCallTrace> toolCalls,
        String model,
        int promptTokens,
        int completionTokens,
        boolean degraded,
        int steps,              // 实际调用模型的次数
        StopReason stopReason   // 为什么停下来
) {
    public record ToolCallTrace(
            String id,          // 本次调用编号，与 tool_call_id 配对
            String name,        // 模型选的工具名
            String arguments,   // 模型给的原始参数字符串
            String result       // 后端执行后回灌给模型的结果
    ) {
    }

    /**
     * ANSWERED = 模型给了答案；MAX_STEPS = 打满上限被截停
     */
    public enum StopReason {ANSWERED, MAX_STEPS}
}
