package com.radu.assistant.model;

import java.util.Map;

/**
 * A tool call requested by the model.
 *
 * @param id        the provider's call id, or a generated one when the provider has none (Ollama)
 * @param name      the tool name
 * @param arguments the arguments as parsed JSON (values are String, Number, Boolean, List, Map or null)
 */
public record ToolCall(String id, String name, Map<String, Object> arguments) {

    public ToolCall {
        arguments = arguments == null ? Map.of() : arguments;
    }
}
