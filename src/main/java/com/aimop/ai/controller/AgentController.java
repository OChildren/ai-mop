package com.aimop.ai.controller;

import com.aimop.ai.agent.AgentService;
import com.aimop.ai.agent.model.AgentAskRequest;
import com.aimop.ai.agent.model.AgentAskResponse;
import com.aimop.common.result.Result;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agent")
public class AgentController {

    @Resource
    private AgentService agentService;

    @PostMapping("/ask")
    public Result<AgentAskResponse> ask(@RequestBody AgentAskRequest request) {
        return Result.success(agentService.ask(request));
    }
}
