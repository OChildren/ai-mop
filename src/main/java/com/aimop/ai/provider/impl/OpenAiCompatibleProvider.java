package com.aimop.ai.provider.impl;

import com.aimop.ai.model.LlmMessage;
import com.aimop.ai.model.LlmRequest;
import com.aimop.ai.model.LlmResult;
import com.aimop.ai.model.StreamChunk;
import com.aimop.ai.provider.LlmProvider;
import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.HashMap;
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
            HashMap<String, Object> body = getStringObjectHashMap(request);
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
            // 回答文本
            String content = llmResponse.at("/choices/0/message/content").asText();
            int promptTokens = llmResponse.at("/usage/prompt_tokens").asInt();
            int completionTokens = llmResponse.at("/usage/completion_tokens").asInt();
            String responseModel = llmResponse.at("/model").asText();

            return new LlmResult(content, promptTokens, completionTokens, responseModel, false);
        } catch (RestClientException e) {
            log.warn("traceId={} | AI服务出现异常,异常原因:{}", MDC.get("traceId"), e.getMessage(), e);
            throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE, "AI服务出现异常,异常原因:" + e.getMessage());
        }

    }

    @NonNull
    private static HashMap<String, Object> getStringObjectHashMap(LlmRequest request) {
        String model = request.model();
        Double temperature = request.temperature();
        ArrayList<Map<String, Object>> msgList = new ArrayList<>();
        for (LlmMessage message : request.messages()) {
            HashMap<String, Object> map = new HashMap<>();
            map.put("role", message.role());
            map.put("content", message.content());
            msgList.add(map);
        }

        HashMap<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("messages", msgList);
        body.put("temperature", temperature);
        body.put("stream", false);
        return body;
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
