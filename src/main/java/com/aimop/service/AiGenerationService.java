package com.aimop.service;

import com.aimop.entity.AiGeneration;

public interface AiGenerationService {

    /**
     * 提交一个任务给AI模型
     */
    String submit(Long userId, String bizType, String promptText);

    AiGeneration query(String taskNo, Long userId);
}
