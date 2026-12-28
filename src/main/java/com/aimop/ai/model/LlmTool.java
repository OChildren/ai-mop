package com.aimop.ai.model;

/**
 * 发给模型看的工具清单项，对应 OpenAI tools[].function
 */
public record LlmTool(String name, String description, String parametersSchema) {
}
