package com.radu.assistant.model;

import java.util.List;

/**
 * One model turn.
 *
 * @param text         text the model wrote (may be empty when it only calls tools)
 * @param toolCalls    tools it wants to run; empty means the turn is finished
 * @param inputTokens  prompt tokens the provider reported, or 0 if unknown
 * @param outputTokens generated tokens the provider reported, or 0 if unknown
 */
public record ModelReply(String text, List<ToolCall> toolCalls, long inputTokens, long outputTokens) {

    public ModelReply {
        text = text == null ? "" : text;
        toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
    }

    public boolean wantsTools() {
        return !toolCalls.isEmpty();
    }
}
