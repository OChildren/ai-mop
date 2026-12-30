package com.aimop.ai.agent;

import com.aimop.ai.agent.model.AgentAskRequest;
import com.aimop.ai.agent.model.AgentAskResponse;
import com.aimop.ai.agent.tool.AgentTool;
import com.aimop.ai.agent.tool.ToolRegistry;
import com.aimop.ai.model.*;
import com.aimop.ai.provider.LlmProvider;
import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 工具调用编排：模型给意图 → 后端执行 → 结果回灌 → 模型给答案。
 * 加入循环调用,设置最大模型调用次数为MAX_STEPS
 */
@Slf4j
@Service
public class AgentService {

    /**
     * 最多多少次模型调用（含最后给答案那一轮），不是工具调用次数
     */
    private static final int MAX_STEPS = 5;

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
        Set<String> visible = new HashSet<>();
        List<String> allowedTools = request.allowedTools();
        for (AgentTool tool : toolRegistry.definitions()) {
            if (allowedTools == null || allowedTools.contains(tool.name())) {
                tools.add(new LlmTool(tool.name(), tool.description(), tool.parametersSchema()));
                visible.add(tool.name());
            }
        }

        //  初始化 messages，跨轮累积
        List<LlmMessage> messages = new ArrayList<>();
        messages.add(LlmMessage.system(SYSTEM_PROMPT));
        messages.add(LlmMessage.user(question));

        //  3. 循环累计量：每一轮的结果都要并进来
        List<AgentAskResponse.ToolCallTrace> traces = new ArrayList<>();
        //  调用模型次数
        int steps = 0;
        int promptTokens = 0;
        int completionTokens = 0;
        boolean degraded = false;
        String responseModel = model;
        for (int step = 1; step <= MAX_STEPS; step++) {
            LlmResult chatResult = llmProvider.chat(new LlmRequest(model, messages, TEMPERATURE, tools));
            steps++;
            responseModel = chatResult.model();
            promptTokens += chatResult.promptTokens();
            completionTokens += chatResult.completionTokens();
            degraded = chatResult.degraded() || degraded;
            //  模型没有调用工具
            if (!chatResult.hasToolCalls()) {
                return new AgentAskResponse(
                        chatResult.content(),
                        traces,
                        responseModel,
                        promptTokens,
                        completionTokens,
                        degraded,
                        steps,
                        AgentAskResponse.StopReason.ANSWERED
                );
            }
            messages.add(LlmMessage.assistantToolCalls(chatResult.toolCalls(), chatResult.content()));
            for (LlmToolCall call : chatResult.toolCalls()) {
                String toolResult = executeTool(call, visible);
                messages.add(LlmMessage.tool(call.id(), toolResult));
                traces.add(new AgentAskResponse.ToolCallTrace(call.id(), call.name(), call.arguments(), toolResult));
            }

        }
        return new AgentAskResponse(
                "已达模型最大调用次数,暂未得出明确结果",
                traces,
                responseModel,
                promptTokens,
                completionTokens,
                degraded,
                steps,
                AgentAskResponse.StopReason.MAX_STEPS
        );
    }

    /**
     * 真正执行一个工具。任何一步失败都转成可读文本回灌，不许抛异常。
     */
    private String executeTool(LlmToolCall call, Set<String> visible) {
        if (!visible.contains(call.name())) {
            return "工具不可用：" + call.name() + "。可用工具：" + visible;
        }
        AgentTool tool = toolRegistry.get(call.name());
        if (tool == null) {
            return "工具不存在：" + call.name() + "。可用工具：" + visible;
        }

        Map<String, Object> args;
        try {
            args = objectMapper.readValue(call.arguments(), new TypeReference<>() {
            });
        } catch (Exception e) {
            return "参数解析失败，arguments 不是合法JSON对象：" + call.arguments();
        }
        String error = validateRequired(tool, args);
        if (error != null) {
            return error;
        }
        try {
            return tool.execute(args);
        } catch (Exception e) {
            return "工具执行异常：" + e.getMessage();
        }
    }

    /**
     * 按工具 schema 的 required 数组做通用必填校验。
     * 返回 null 表示放行；返回文本表示错误，直接当 tool 结果回灌。
     */
    private String validateRequired(AgentTool tool, Map<String, Object> args) {
        try {
            JsonNode schema = objectMapper.readTree(tool.parametersSchema());
            JsonNode required = schema.at("/required");
            if (required == null || !required.isArray() || required.isEmpty()) {
                return null;
            }
            for (JsonNode a : required) {
                String text = a.asText();
                if (args == null || !args.containsKey(text) || args.get(text) == null) {
                    return "参数缺失：" + text + "（必填）";
                }
                Object value = args.get(text);
                if (String.valueOf(value).isBlank()) {
                    return "参数缺失：" + text + "（必填）";
                }
            }
            return null;
        } catch (Exception e) {
            log.warn("traceId={} | 工具参数说明不合法：{} | 异常信息:{}", MDC.get("traceId"), tool.name(), e.getMessage(), e);
            return "工具参数说明不合法：" + tool.name();
        }
    }

}
