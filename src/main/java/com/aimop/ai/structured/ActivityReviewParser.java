package com.aimop.ai.structured;

import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

/**
 * 把模型返回的文本解析成结构化结果。
 * 定位：Provider 与 业务逻辑之间的一道边界。
 */
@Component
public class ActivityReviewParser {

    @Resource
    private ObjectMapper objectMapper;

    public ActivityReviewResult parse(String content) {

        if (content == null || content.isBlank()) {
            throw new BizException(ResultCode.PARAM_INVALID, "content(模型文本内容)不能为空");
        }

        //  找到左大括号第一次出现的位置
        int indexOfLeftBrace = content.indexOf("{");
        //  找到右大括号最后一次出现的位置
        int indexOfRightBrace = content.lastIndexOf("}");
        if (indexOfLeftBrace == -1 || indexOfRightBrace == -1
                || indexOfLeftBrace > indexOfRightBrace) {
            throw new BizException(ResultCode.PARAM_INVALID, "模型回答内容中未包含正确的JSON字符串");
        }
        //  截取出来完整的JSON String.substring(int, int) 左闭右开
        String fullJsonString = content.substring(indexOfLeftBrace, indexOfRightBrace + 1);

        try {
            return objectMapper.readValue(fullJsonString, ActivityReviewResult.class);
        } catch (JsonProcessingException e) {
            Throwable cause = e.getCause();
            if (cause instanceof BizException bizException) {
                throw bizException;
            }
            throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE, "模型回答内容JSON结构化异常");
        }

    }
}
