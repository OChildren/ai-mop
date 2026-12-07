package com.aimop.ai.controller;

import com.aimop.ai.model.LlmRequest;
import com.aimop.ai.model.LlmResult;
import com.aimop.ai.provider.LlmProvider;
import com.aimop.ai.structured.ActivityReviewParser;
import com.aimop.ai.structured.ActivityReviewResult;
import com.aimop.common.result.Result;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

@Slf4j
@RestController
@RequestMapping("/api/llm")
public class LlmController {

    @Resource
    private LlmProvider llmProvider;
    @Resource
    private ActivityReviewParser activityReviewParser;

    @PostMapping("/chat")
    public Result<LlmResult> chat(@RequestBody LlmRequest llmRequest) {
        LlmResult chat = llmProvider.chat(llmRequest);
        return Result.success(chat);
    }

    @PostMapping("/review")
    public Result<ActivityReviewResult> review(@RequestBody String content) {
        ActivityReviewResult parse = activityReviewParser.parse(content);
        return Result.success(parse);
    }

    @PostMapping("/chat/stream")
    public SseEmitter stream(@RequestBody LlmRequest llmRequest){
        SseEmitter emitter = new SseEmitter(30_000L);
        llmProvider.stream(llmRequest, chunk -> {
            try{
                emitter.send(chunk.delta());
            } catch (IOException e) {
                emitter.completeWithError(e);
                return;
            }
            if (chunk.last()){
                emitter.complete();
            }
        });
        return emitter;
    }
}
