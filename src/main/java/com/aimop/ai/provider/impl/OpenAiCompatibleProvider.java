package com.aimop.ai.provider.impl;

import com.aimop.ai.model.*;
import com.aimop.ai.provider.LlmProvider;
import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Slf4j
@Component
@ConditionalOnProperty(name = "llm.provider", havingValue = "openai-compatible")
public class OpenAiCompatibleProvider implements LlmProvider {

    SimpleClientHttpRequestFactory simpleClientHttpRequestFactory = new SimpleClientHttpRequestFactory();

    private final RestClient restClient;

    public OpenAiCompatibleProvider(
            @Value("${llm.base-url}") String baseUrl,
            @Value("${llm.api-key}") String apiKey,
            @Value("${llm.connect-timeout-ms}") int connectTimeout,
            @Value("${llm.read-timeout-ms}") int readTimeout
    ) {
        if (apiKey == null || apiKey.isBlank()) {
            //  未配置apikey
            throw new BizException(ResultCode.PARAM_INVALID, "未配置LLM_API_KEY");
        }
        simpleClientHttpRequestFactory.setConnectTimeout(connectTimeout);
        simpleClientHttpRequestFactory.setReadTimeout(readTimeout);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(simpleClientHttpRequestFactory)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultHeader("Content-Type", "application/json").build();
    }

    @Override
    public LlmResult chat(LlmRequest request) {
        try {
            HashMap<String, Object> body = buildBody(request);
            JsonNode llmResponse = restClient.post()
                    .uri("/chat/completions")
                    .body(body).retrieve()
                    .body(JsonNode.class);
            if (llmResponse == null
                    || llmResponse.get("choices") == null
                    || !llmResponse.get("choices").isArray()
                    || llmResponse.get("choices").isEmpty()) {
                log.warn("traceId={} | AI服务出现异常", MDC.get("traceId"));
                throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE);
            }

            JsonNode messageNode = llmResponse.at("/choices/0/message");

            // 有 tool_calls 时 content 常是 null，不能直接 asText()
            JsonNode contentNode = messageNode.get("content");
            String content = (contentNode == null || contentNode.isNull()) ? "" : contentNode.asText();

            // 模型返回的调用意图
            List<LlmToolCall> toolCalls = new ArrayList<>();
            JsonNode toolCallsNode = messageNode.get("tool_calls");
            if (toolCallsNode != null && toolCallsNode.isArray()) {
                for (JsonNode tc : toolCallsNode) {
                    JsonNode argsNode = tc.path("function").path("arguments");
                    toolCalls.add(new LlmToolCall(
                            tc.path("id").asText(),
                            tc.path("function").path("name").asText(),
                            argsNode.isTextual() ? argsNode.asText() : argsNode.toString()
                    ));
                }
            }

            int promptTokens = llmResponse.at("/usage/prompt_tokens").asInt();
            int completionTokens = llmResponse.at("/usage/completion_tokens").asInt();
            String responseModel = llmResponse.at("/model").asText();

            return new LlmResult(content, promptTokens, completionTokens, responseModel, false, toolCalls);
        } catch (RestClientException e) {
            log.warn("traceId={} | AI服务出现异常,异常原因:{}", MDC.get("traceId"), e.getMessage(), e);
            throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE, "AI服务出现异常,异常原因:" + e.getMessage());
        }

    }

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private HashMap<String, Object> buildBody(LlmRequest request) {
        ArrayList<Map<String, Object>> msgList = new ArrayList<>();
        for (LlmMessage message : request.messages()) {
            HashMap<String, Object> map = new HashMap<>();
            map.put("role", message.role());
            map.put("content", message.content());

            // ① assistant 带 tool_calls：结构是 {id, type:"function", function:{name, arguments}}
            if (message.toolCalls() != null && !message.toolCalls().isEmpty()) {
                List<Map<String, Object>> tcList = new ArrayList<>();
                for (LlmToolCall tc : message.toolCalls()) {
                    Map<String, Object> fn = new HashMap<>();
                    fn.put("name", tc.name());
                    fn.put("arguments", tc.arguments());   // 原样字符串，别再解析
                    Map<String, Object> item = new HashMap<>();
                    item.put("id", tc.id());
                    item.put("type", "function");
                    item.put("function", fn);
                    tcList.add(item);
                }
                map.put("tool_calls", tcList);
            }

            // ② tool 消息必须带 tool_call_id，用来和上一次的调用配对
            if (LlmMessage.TOOL.equals(message.role())) {
                map.put("tool_call_id", message.toolCallId());
            }
            msgList.add(map);
        }

        HashMap<String, Object> body = new HashMap<>();
        body.put("model", request.model());
        body.put("messages", msgList);
        body.put("temperature", request.temperature());
        body.put("stream", false);

        // ③ 只有 tools 非空才带这个字段
        if (request.tools() != null && !request.tools().isEmpty()) {
            List<Map<String, Object>> toolList = new ArrayList<>();
            for (LlmTool tool : request.tools()) {
                Map<String, Object> fn = new HashMap<>();
                fn.put("name", tool.name());
                fn.put("description", tool.description());
                fn.put("parameters", readTree(tool.parametersSchema())); // 见坑 1
                Map<String, Object> item = new HashMap<>();
                item.put("type", "function");
                item.put("function", fn);
                toolList.add(item);
            }
            body.put("tools", toolList);
        }
        return body;
    }

    private static JsonNode readTree(String schema) {
        try {
            return MAPPER.readTree(schema);
        } catch (Exception e) {
            throw new BizException(ResultCode.PARAM_INVALID, "工具 parametersSchema 不是合法JSON");
        }
    }




    @Override
    public String name() {
        return "openai-compatible";
    }

    @Override
    public void stream(LlmRequest llmRequest, Consumer<StreamChunk> streamChunkConsumer) {
        String content = chat(llmRequest).content();
        streamChunkConsumer.accept(
                new StreamChunk(content, true)
        );
    }
}
