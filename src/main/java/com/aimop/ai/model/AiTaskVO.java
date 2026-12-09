package com.aimop.ai.model;

public record AiTaskVO(
        String taskNo,
        Integer status,
        String statusDesc,
        String content,
        String errorMsg,
        Integer durationMs
) {}
