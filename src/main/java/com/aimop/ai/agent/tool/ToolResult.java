package com.aimop.ai.agent.tool;

public record ToolResult(String text, int promptTokens, int completionTokens) {
    public static ToolResult text(String text) {
        return new ToolResult(text, 0, 0);
    }
}
