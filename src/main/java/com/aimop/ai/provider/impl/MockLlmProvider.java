package com.aimop.ai.provider.impl;

import com.aimop.ai.model.LlmMessage;
import com.aimop.ai.model.LlmRequest;
import com.aimop.ai.model.LlmResult;
import com.aimop.ai.model.StreamChunk;
import com.aimop.ai.provider.LlmProvider;
import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Consumer;

@Component
@ConditionalOnProperty(name = "llm.provider", havingValue = "mock", matchIfMissing = true)
public class MockLlmProvider implements LlmProvider {
    @Override
    public LlmResult chat(LlmRequest request) {
        List<LlmMessage> messages = request.messages();
        String content = getString(messages);
        // 本阶段可以粗略按“字符数”估算，不要把估算值说成真实计费值
        // 输入Tokens应该是所有轮数的和
        int requestTokens = 0;
        for (LlmMessage ms : messages){
            requestTokens += ms.content().length();
        }
        // "【Mock 响应】已收到：" + 最后一条用户消息
        String resultMockContent = "【Mock 响应】已收到：" + content;
        int responseTokens = resultMockContent.length();
        //  构建 LlmResult
        return new LlmResult(resultMockContent, requestTokens, responseTokens, "mock", true);
    }

    @NonNull
    private static String getString(List<LlmMessage> messages) {
        String content = null;
        if (!messages.isEmpty()) {
            for (int i = messages.size() - 1; i >= 0; i--) {
                LlmMessage llmMessage = messages.get(i);
                if (LlmMessage.USER.equals(llmMessage.role())) {
                    content = llmMessage.content();
                    break;
                }
            }
        } else {
            //  对话请求中 messages 为空
            throw new BizException(ResultCode.PARAM_INVALID, "对话messages不能为空");
        }
        if (content == null) {
            //  说明没有找到user
            throw new BizException(ResultCode.PARAM_INVALID, "对话角色中未找到user");
        }
        return content;
    }

    @Override
    public String name() {
        return "mock";
    }

    @Override
    public void stream(LlmRequest llmRequest, Consumer<StreamChunk> streamChunkConsumer) {
        String lastUserContent = getString(llmRequest.messages());
        streamChunkConsumer.accept(new StreamChunk("【流式 Mock 响应】", false));
        streamChunkConsumer.accept(new StreamChunk("已收到：", false));
        streamChunkConsumer.accept(new StreamChunk(lastUserContent, true));
    }
}
