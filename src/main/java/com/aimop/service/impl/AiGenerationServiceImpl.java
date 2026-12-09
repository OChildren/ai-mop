package com.aimop.service.impl;

import com.aimop.ai.model.LlmMessage;
import com.aimop.ai.model.LlmRequest;
import com.aimop.ai.model.LlmResult;
import com.aimop.ai.provider.LlmProvider;
import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import com.aimop.entity.AiGeneration;
import com.aimop.enums.AiTaskStatus;
import com.aimop.mapper.AiGenerationMapper;
import com.aimop.service.AiGenerationService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class AiGenerationServiceImpl implements AiGenerationService {

    @Resource
    private AiGenerationMapper aiGenerationMapper;
    @Resource(name = "aiTaskExecutor")
    private ThreadPoolTaskExecutor aiTaskExecutor;
    @Resource
    private LlmProvider llmProvider;


    @Override
    public String submit(Long userId, String bizType, String promptText) {

        String taskNo = UUID.randomUUID().toString().replace("-", "");
        AiGeneration aiGeneration = new AiGeneration();
        aiGeneration.setTaskNo(taskNo);
        aiGeneration.setUserId(userId);
        aiGeneration.setBizType(bizType);
        aiGeneration.setPromptText(promptText);
        //  测试暂时写这个
        aiGeneration.setModelName("mock");
        //  初始化状态为待执行
        aiGeneration.setStatus(AiTaskStatus.PENDING.getCode());
        aiGenerationMapper.insert(aiGeneration);
        String traceId = MDC.get("traceId");
        aiTaskExecutor.execute(() -> runTask(taskNo, traceId));
        return taskNo;
    }

    @Override
    public AiGeneration query(String taskNo, Long userId) {
        LambdaQueryWrapper<AiGeneration> wrapper = new LambdaQueryWrapper<>();
        AiGeneration aiGeneration = aiGenerationMapper.selectOne(wrapper
                .eq(AiGeneration::getTaskNo, taskNo)
                .eq(AiGeneration::getUserId, userId)
        );
        if (aiGeneration == null){
            throw new BizException(ResultCode.AI_TASK_NOT_FOUND, "根据userId=["+userId+"] taskNo=["+taskNo+"] 未查询到相关任务");
        }
        return aiGeneration;
    }

    private void runTask(String taskNo,String traceId) {
        if (traceId != null){
            MDC.put("traceId", traceId);
        }
        //  记录开始时间戳
        long start = System.currentTimeMillis();
        try {
            //  先查刚才insert的任务
            AiGeneration aiGeneration = aiGenerationMapper.selectOne(new LambdaQueryWrapper<AiGeneration>()
                    .eq(AiGeneration::getTaskNo, taskNo));
            if (aiGeneration == null) {
                log.warn("traceId={} | taskNo={} | 任务不存在", MDC.get("traceId"), taskNo);
                return;
            }
            int rows = aiGenerationMapper.update(null, Wrappers.<AiGeneration>lambdaUpdate()
                    .eq(AiGeneration::getTaskNo, taskNo)
                    .eq(AiGeneration::getStatus, AiTaskStatus.PENDING.getCode())
                    .set(AiGeneration::getStatus, AiTaskStatus.RUNNING.getCode())
            );
            if (rows != 1) {
                log.warn("taskNo={} | 状态已被他人变更，放弃执行", taskNo);
                return;
            }
            LlmResult result = llmProvider.chat(new LlmRequest(
                    aiGeneration.getModelName(),
                    List.of(LlmMessage.user(aiGeneration.getPromptText())),
                    0.0));
            //  模型调用完成 更新ai任务状态表的状态
            aiGenerationMapper.update(null, Wrappers.<AiGeneration>lambdaUpdate()
                    .eq(AiGeneration::getTaskNo, taskNo)
                    .eq(AiGeneration::getStatus, AiTaskStatus.RUNNING.getCode())
                    .set(AiGeneration::getStatus, AiTaskStatus.SUCCESS.getCode())
                    .set(AiGeneration::getDurationMs, (int) (System.currentTimeMillis() - start))
                    .set(AiGeneration::getContent, result.content())
                    .set(AiGeneration::getPromptTokens, result.promptTokens())
                    .set(AiGeneration::getTotalTokens, result.totalTokens())
            );
        } catch (Exception e) {
            log.error("traceId={} | taskNo={} | 调用模型出现异常，异常信息：{}", MDC.get("traceId"), taskNo, e.getMessage());
            String msg = e.getMessage() == null ? e.toString() : e.getMessage();

            aiGenerationMapper.update(null, Wrappers.<AiGeneration>lambdaUpdate()
                    .eq(AiGeneration::getTaskNo, taskNo)
                    .eq(AiGeneration::getStatus, AiTaskStatus.RUNNING.getCode())
                    .set(AiGeneration::getStatus, AiTaskStatus.FAILED.getCode())
                    .set(AiGeneration::getErrorMsg, msg.length() > 1000 ? msg.substring(0, 1000) : msg)
                    .set(AiGeneration::getDurationMs, (int) (System.currentTimeMillis() - start))
            );
        }finally {
            MDC.remove("traceId");
        }
    }
}
