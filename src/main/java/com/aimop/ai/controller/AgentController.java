package com.aimop.ai.controller;

import com.aimop.ai.agent.AgentService;
import com.aimop.ai.agent.model.AgentAskRequest;
import com.aimop.ai.agent.model.AgentAskResponse;
import com.aimop.common.result.Result;
import com.aimop.entity.AgentStepTrace;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/agent")
public class AgentController {

    @Resource
    private AgentService agentService;

    @PostMapping("/ask")
    public Result<AgentAskResponse> ask(@RequestBody AgentAskRequest request) {
        return Result.success(agentService.ask(request));
    }

    @GetMapping("/trace/{traceId}")
    public Result<List<AgentStepTrace>> trace(@PathVariable String traceId) {
        return Result.success(agentService.listTrace(traceId));
    }

}
