package com.aimop.ai.agent.tool;

import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class EchoTool implements AgentTool{
    @Override
    public String name() {
        return "echo";
    }

    @Override
    public String description() {
        return "原样返回传入的文本，用于测试工具调用链路是否打通";
    }

    @Override
    public String parametersSchema() {
        return """
                {"type":"object","properties":{"text":{"type":"string","description":"要原样返回的文本"}},"required":["text"]}
                """;
    }

    @Override
    public String execute(Map<String, Object> args) {
        if (args == null || args.isEmpty()){
            return "参数缺失：text（需要非空字符串）";
        }
        Object text = args.get("text");
        if (text == null || String.valueOf(text).isBlank()){
            return "参数缺失：text（需要非空字符串）";
        }
        return text.toString();
    }
}
