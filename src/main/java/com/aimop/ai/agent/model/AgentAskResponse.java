package com.aimop.ai.agent.model;

import java.util.List;

public record AgentAskResponse(
        String answer,
        //  本轮实际执行了哪些工具（排查/演示用）
        List<ToolCallTrace> toolCalls,
        String model,
        int promptTokens,
        int completionTokens,
        boolean degraded
) {
    public record ToolCallTrace(
            String id,          // 本次调用编号，与 tool_call_id 配对
            String name,        // 模型选的工具名
            String arguments,   // 模型给的原始参数字符串
            String result       // 后端执行后回灌给模型的结果
    ) {
    }
}
