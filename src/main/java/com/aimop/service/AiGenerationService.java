package com.aimop.service;

public interface AiGenerationService {

    /**
     * 提交一个任务给AI模型
     */
    String submit(Long userId, String bizType, String promptText);
}
