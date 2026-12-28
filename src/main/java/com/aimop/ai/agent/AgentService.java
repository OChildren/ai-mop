package com.aimop.ai.agent;

import com.aimop.ai.agent.model.AgentAskRequest;
import com.aimop.ai.agent.model.AgentAskResponse;
import com.aimop.ai.agent.tool.AgentTool;
import com.aimop.ai.agent.tool.ToolRegistry;
import com.aimop.ai.model.LlmMessage;
import com.aimop.ai.model.LlmRequest;
import com.aimop.ai.model.LlmResult;
import com.aimop.ai.model.LlmTool;
import com.aimop.ai.model.LlmToolCall;
import com.aimop.ai.provider.LlmProvider;
import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 工具调用编排：模型给意图 → 后端执行 → 结果回灌 → 模型给答案。
 * D1 只跑一圈工具，不做循环（循环是 D3）。
 */
@Service
public class AgentService {

    private static final String SYSTEM_PROMPT =
            "你是一个可以使用工具的助手。需要查数据或执行动作时调用工具，不需要就直接回答。";
    private static final double TEMPERATURE = 0.1D;

    private final ToolRegistry toolRegistry;
    private final LlmProvider llmProvider;
    private final ObjectMapper objectMapper;
    private final String model;

    public AgentService(ToolRegistry toolRegistry,
                        LlmProvider llmProvider,
                        ObjectMapper objectMapper,
                        @Value("${llm.model}") String model) {
        this.toolRegistry = toolRegistry;
        this.llmProvider = llmProvider;
        this.objectMapper = objectMapper;
        this.model = model;
    }

    public AgentAskResponse ask(AgentAskRequest request) {
        if (request == null || request.question() == null || request.question().isBlank()) {
            throw new BizException(ResultCode.PARAM_INVALID, "question不能为空");
        }
        String question = request.question();

        //  1. 工具清单：AgentTool 只交出 name/description/parametersSchema，execute 不进清单
        List<LlmTool> tools = new ArrayList<>();
        for (AgentTool tool : toolRegistry.definitions()) {
            tools.add(new LlmTool(tool.name(), tool.description(), tool.parametersSchema()));
        }

        //  2. 第一轮：带工具问模型，拿调用意图
        List<LlmMessage> messages = new ArrayList<>();
        messages.add(LlmMessage.system(SYSTEM_PROMPT));
        messages.add(LlmMessage.user(question));
        LlmResult first = llmProvider.chat(new LlmRequest(model, messages, TEMPERATURE, tools));

        //  模型没调工具，直接回答
        if (!first.hasToolCalls()) {
            return new AgentAskResponse(
                    first.content(),
                    List.of(),
                    first.model(),
                    first.promptTokens(),
                    first.completionTokens(),
                    first.degraded()
            );
        }

        //  3. 追加 assistant(tool_calls)，再逐个执行工具、回灌 tool 消息
        messages.add(LlmMessage.assistantToolCalls(first.toolCalls(), first.content()));
        List<AgentAskResponse.ToolCallTrace> traces = new ArrayList<>();
        for (LlmToolCall call : first.toolCalls()) {
            String result = executeTool(call);
            messages.add(LlmMessage.tool(call.id(), result));
            traces.add(new AgentAskResponse.ToolCallTrace(
                    call.id(), call.name(), call.arguments(), result
            ));
        }

        //  4. 第二轮：messages 里已有 tool_calls + tool 结果；必须继续带 tools，否则接口 400
        LlmResult second = llmProvider.chat(new LlmRequest(model, messages, TEMPERATURE, tools));
        return new AgentAskResponse(
                second.content(),
                traces,
                second.model(),
                first.promptTokens() + second.promptTokens(),
                first.completionTokens() + second.completionTokens(),
                first.degraded() || second.degraded()
        );
    }

    /**
     * 真正执行一个工具。任何一步失败都转成可读文本回灌，不许抛异常。
     */
    private String executeTool(LlmToolCall call) {
        AgentTool tool = toolRegistry.get(call.name());
        if (tool == null) {
            List<String> names = new ArrayList<>();
            for (AgentTool t : toolRegistry.definitions()) {
                names.add(t.name());
            }
            return "工具不存在：" + call.name() + "。可用工具：" + names;
        }

        Map<String, Object> args;
        try {
            args = objectMapper.readValue(call.arguments(), new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            return "参数解析失败，arguments 不是合法JSON对象：" + call.arguments();
        }

        try {
            return tool.execute(args);
        } catch (Exception e) {
            return "工具执行异常：" + e.getMessage();
        }
    }
}
