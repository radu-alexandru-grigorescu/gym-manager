package com.radu.assistant.model;

import java.util.List;

/**
 * One message of a provider-neutral conversation.
 *
 * @param role      who wrote it
 * @param content   the text (for TOOL messages: the tool's JSON result)
 * @param toolCalls tool calls the assistant asked for (ASSISTANT messages only; otherwise empty)
 * @param toolCall  the call this message answers (TOOL messages only; otherwise null)
 */
public record ChatMessage(Role role, String content, List<ToolCall> toolCalls, ToolCall toolCall) {

    public enum Role { USER, ASSISTANT, TOOL }

    public ChatMessage {
        content = content == null ? "" : content;
        toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
    }

    public static ChatMessage user(String content) {
        return new ChatMessage(Role.USER, content, List.of(), null);
    }

    public static ChatMessage assistant(String content) {
        return new ChatMessage(Role.ASSISTANT, content, List.of(), null);
    }

    public static ChatMessage assistant(String content, List<ToolCall> toolCalls) {
        return new ChatMessage(Role.ASSISTANT, content, toolCalls, null);
    }

    public static ChatMessage toolResult(ToolCall call, String resultJson) {
        return new ChatMessage(Role.TOOL, resultJson, List.of(), call);
    }
}
