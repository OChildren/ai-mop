package com.aimop.ai.agent.model;

import java.util.List;

/**
 * @param question
 * @param allowedTools 可见工具列表:null 全部可见 ["echo"] 仅echo可见 [] 全部不可见
 */
public record AgentAskRequest(String question, List<String> allowedTools) {
}
