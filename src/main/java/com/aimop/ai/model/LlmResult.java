package com.aimop.ai.model;

import java.util.List;

/**
 * 一次调用输出
 *
 * @param content          输出结果
 * @param promptTokens     输入Token量
 * @param completionTokens 输出Token量
 * @param model            模型
 * @param degraded         降级?
 */
public record LlmResult(String content, int promptTokens, int completionTokens, String model, boolean degraded,
                        List<LlmToolCall> toolCalls) {
    public LlmResult(String content, int promptTokens, int completionTokens, String model, boolean degraded) {
        this(content, promptTokens, completionTokens, model, degraded, List.of());
    }

    public boolean hasToolCalls() {
        return toolCalls != null && !toolCalls.isEmpty();
    }

    public int totalTokens() {
        return promptTokens + completionTokens;
    }
}
