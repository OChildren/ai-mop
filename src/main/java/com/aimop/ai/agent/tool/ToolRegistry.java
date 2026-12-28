package com.aimop.ai.agent.tool;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class ToolRegistry {
    private final Map<String, AgentTool> tools = new LinkedHashMap<>();

    public ToolRegistry(List<AgentTool> agentTools) {
        if (agentTools != null && !agentTools.isEmpty()) {
            for (AgentTool agentTool : agentTools) {
                String name = agentTool.name();
                if (name == null || name.isBlank()) {
                    throw new IllegalStateException("工具名不能为空：" + agentTool.getClass().getName());
                }
                if (tools.containsKey(name)) {
                    throw new IllegalStateException("工具名重复：" + name);
                }
                tools.put(name, agentTool);
            }
        }
        log.info("ToolRegistry 注册 {} 个工具：{}", tools.size(), tools.keySet());
    }

    public AgentTool get(String name) {
        return tools.get(name);
    }

    public List<AgentTool> definitions() {
        return List.copyOf(tools.values());
    }
}
