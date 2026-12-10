package com.radu.assistant.model;

import java.util.List;

/**
 * A chat model that can call tools. Implementations translate these provider-neutral types to one
 * provider's API (Ollama today; Claude can be added next to it) so the rest of the assistant never
 * depends on a specific provider.
 */
public interface AssistantModel {

    /** Shown in the UI and recorded with each answer, e.g. "ollama/qwen3:8b". */
    String name();

    /**
     * One model turn: given the conversation so far and the tools it may call, returns either text
     * (the turn is finished) or tool calls (the caller runs them and calls this again).
     *
     * @throws AssistantUnavailableException when the model can't be reached or answers with an error
     */
    ModelReply chat(String systemPrompt, List<ChatMessage> messages, List<ToolSpec> tools);
}
