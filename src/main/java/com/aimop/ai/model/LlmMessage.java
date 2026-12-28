package com.aimop.ai.model;

import java.util.List;

/**
 * 对话消息
 *
 * @param role
 * @param content
 */
public record LlmMessage(String role, String content, String toolCallId, List<LlmToolCall> toolCalls) {

    public static final String SYSTEM = "system";
    public static final String USER = "user";
    public static final String ASSISTANT = "assistant";
    public static final String TOOL = "tool";

    // 兼容旧的两参用法
    public LlmMessage(String role, String content) {
        this(role, content, null, null);
    }

    //  三个静态工厂方法
    public static LlmMessage system(String content) {
        return new LlmMessage(SYSTEM, content);
    }

    public static LlmMessage user(String content) {
        return new LlmMessage(USER, content);
    }

    public static LlmMessage assistant(String content) {
        return new LlmMessage(ASSISTANT, content);
    }

    // 新增两个工厂
    public static LlmMessage tool(String toolCallId, String content) {
        return new LlmMessage(TOOL, content, toolCallId, null);
    }
    public static LlmMessage assistantToolCalls(List<LlmToolCall> toolCalls, String content) {
        return new LlmMessage(ASSISTANT, content == null ? "" : content, null, toolCalls);
    }
}
