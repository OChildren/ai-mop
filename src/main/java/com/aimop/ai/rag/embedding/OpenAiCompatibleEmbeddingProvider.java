package com.aimop.ai.rag.embedding;

import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.HashMap;

@Slf4j
@Component
@ConditionalOnProperty(name = "embedding.provider", havingValue = "openai-compatible")
public class OpenAiCompatibleEmbeddingProvider implements EmbeddingProvider {

    private final RestClient restClient;
    private final int dimensions;
    private final String model;

    public OpenAiCompatibleEmbeddingProvider(
            @Value("${embedding.base-url}") String baseUrl,
            @Value("${embedding.api-key}") String apiKey,
            @Value("${embedding.model}") String model,
            @Value("${embedding.dimensions}") int dimensions,
            @Value("${embedding.connect-timeout-ms}") int connectTimeout,
            @Value("${embedding.read-timeout-ms}") int readTimeout
    ) {
        this.dimensions = dimensions;
        this.model = model;
        if (apiKey == null || apiKey.isBlank()) {
            //  未配置 embedding apikey
            throw new BizException(ResultCode.PARAM_INVALID, "未配置embedding的apikey");
        }
        SimpleClientHttpRequestFactory simpleClientHttpRequestFactory = new SimpleClientHttpRequestFactory();
        simpleClientHttpRequestFactory.setConnectTimeout(connectTimeout);
        simpleClientHttpRequestFactory.setReadTimeout(readTimeout);
        restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultHeader("Content-Type", "application/json")
                .requestFactory(simpleClientHttpRequestFactory).build();
    }

    @Override
    public int dimension() {
        return dimensions;
    }

    @Override
    public float[] embed(String text) {
        try {
            //  文本为空的话 返回0向量
            if (text == null || text.isBlank()) {
                return new float[dimensions];
            }
            HashMap<String, Object> body = new HashMap<>();
            body.put("model", model);
            body.put("input", text);
            // 硅基流动不支持dimensions字段 先注释掉
//            body.put("dimensions", dimensions);
            JsonNode response = restClient.post()
                    .uri("/embeddings")
                    .body(body).retrieve()
                    .body(JsonNode.class);
            if (response == null
                    || response.get("data") == null
                    || !response.get("data").isArray()
                    || !response.at("/data/0/embedding").isArray()) {
                log.warn("traceId={} | AI服务出现异常", MDC.get("traceId"));
                throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE);
            }
            JsonNode embNode = response.at("/data/0/embedding");
            if (embNode.size() != dimensions) {
                throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE, "embeddings模型生成向量维度与预设不符");
            }
            float[] vector = new float[embNode.size()];
            int i = 0;
            for (JsonNode item : embNode) {
                vector[i++] = item.floatValue();
            }
            return vector;
        } catch (RestClientException e) {
            log.warn("traceId={} | AI服务出现异常,异常原因:{}", MDC.get("traceId"), e.getMessage(), e);
            throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE, "生成向量过程出现异常:" + e.getMessage());
        }
    }

    @Override
    public String name() {
        return "openai-compatible";
    }
}
