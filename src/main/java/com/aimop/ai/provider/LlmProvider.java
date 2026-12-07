package com.aimop.ai.provider;

import com.aimop.ai.model.LlmRequest;
import com.aimop.ai.model.LlmResult;
import com.aimop.ai.model.StreamChunk;

import java.util.function.Consumer;

public interface LlmProvider {

    /**
     * 执行一次与大模型的对话调用
     */
    LlmResult chat(LlmRequest request);

    /**
     * 当前 provider 的名称
     */
    String name();

    /**
     * 流式对话
     */
    void stream(LlmRequest llmRequest, Consumer<StreamChunk> streamChunkConsumer);
}
