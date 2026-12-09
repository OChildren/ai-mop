package com.aimop.ai.controller;

import com.aimop.ai.model.AiTaskVO;
import com.aimop.ai.model.SubmitRequest;
import com.aimop.common.result.Result;
import com.aimop.entity.AiGeneration;
import com.aimop.enums.AiTaskStatus;
import com.aimop.service.AiGenerationService;
import com.aimop.util.UserContext;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/ai/task")
public class AiTaskController {

    @Resource
    private AiGenerationService aiGenerationService;

    @PostMapping
    public Result<String> submit(@Valid @RequestBody SubmitRequest submitRequest) {
        Long userId = UserContext.getUserId();
        String taskNo = aiGenerationService.submit(userId, submitRequest.bizType(), submitRequest.promptText());
        return Result.success(taskNo);
    }

    @GetMapping("/{taskNo}")
    public Result<AiTaskVO> query(@PathVariable String taskNo) {
        Long userId = UserContext.getUserId();
        AiGeneration aiGenerationResult = aiGenerationService.query(taskNo, userId);
        AiTaskStatus aiTaskStatus = AiTaskStatus.of(aiGenerationResult.getStatus());
        return Result.success(
                new AiTaskVO(
                        aiGenerationResult.getTaskNo(),
                        aiGenerationResult.getStatus(),
                        aiTaskStatus.getMessage(),
                        aiGenerationResult.getContent(),
                        aiGenerationResult.getErrorMsg(),
                        aiGenerationResult.getDurationMs()
                )
        );
    }
}
