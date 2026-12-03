package com.aimop.ai.controller;

import com.aimop.ai.model.LlmRequest;
import com.aimop.ai.model.LlmResult;
import com.aimop.ai.provider.LlmProvider;
import com.aimop.common.result.Result;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/llm")
public class LlmController {

    @Resource
    private LlmProvider llmProvider;

    @PostMapping("/chat")
    public Result<LlmResult> chat(@RequestBody LlmRequest llmRequest){
        LlmResult chat = llmProvider.chat(llmRequest);
        return Result.success(chat);
    }
}
