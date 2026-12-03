package com.aimop.ai.model;

/**
 * 对话消息
 * @param role
 * @param content
 */
public record LlmMessage(String role, String content) {

    private static final String SYSTEM = "system";
    private static final String USER = "user";
    private static final String ASSISTANT = "assistant";


    //  三个静态工厂方法
    public static LlmMessage system(String content){
        return new LlmMessage(SYSTEM, content);
    }
    public static LlmMessage user(String content){
        return new LlmMessage(USER, content);
    }
    public static LlmMessage assistant(String content){
        return new LlmMessage(ASSISTANT, content);
    }



}
