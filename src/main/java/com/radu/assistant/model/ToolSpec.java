package com.radu.assistant.model;

import java.util.Map;

/**
 * A tool the model may call.
 *
 * @param name        snake_case tool name
 * @param description what it does and when to use it; this is what the model reads to choose a tool
 * @param parameters  JSON Schema of the arguments, as nested maps
 */
public record ToolSpec(String name, String description, Map<String, Object> parameters) {
}
