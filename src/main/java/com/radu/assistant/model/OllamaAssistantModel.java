package com.radu.assistant.model;

import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.radu.assistant.AssistantProperties;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * A local model served by Ollama, through its /api/chat endpoint (non-streaming, with tools).
 *
 * Ollama's tool-calling format: tools are {"type":"function","function":{name, description, parameters}};
 * the model's calls come back in message.tool_calls[].function {name, arguments}, with arguments as a
 * JSON object; results go back as {"role":"tool","tool_name":..., "content":...}. Ollama has no call ids,
 * so one is generated per call.
 */
public class OllamaAssistantModel implements AssistantModel {

    private final AssistantProperties.Ollama settings;
    private final RestClient http;
    private final ObjectMapper json;

    public OllamaAssistantModel(AssistantProperties.Ollama settings, RestClient.Builder builder, ObjectMapper json) {
        this.settings = settings;
        this.json = json;
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(HttpClient.newHttpClient());
        requestFactory.setReadTimeout(settings.timeout());
        this.http = builder.baseUrl(settings.baseUrl()).requestFactory(requestFactory).build();
    }

    @Override
    public String name() {
        return "ollama/" + settings.model();
    }

    @Override
    public ModelReply chat(String systemPrompt, List<ChatMessage> messages, List<ToolSpec> tools) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("model", settings.model());
        request.put("messages", toOllamaMessages(systemPrompt, messages));
        if (!tools.isEmpty()) request.put("tools", tools.stream().map(OllamaAssistantModel::toOllamaTool).toList());
        request.put("stream", false);
        if (settings.think() != null) request.put("think", settings.think());
        // Low temperature: answers come from tool results, not creativity.
        request.put("options", Map.of("num_ctx", settings.contextLength(), "temperature", 0.2));

        JsonNode response;
        try {
            response = http.post().uri("/api/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException e) {
            throw new AssistantUnavailableException("Ollama answered " + e.getStatusCode().value() + ": "
                    + ollamaError(e.getResponseBodyAsString()), e);
        } catch (RestClientException e) {
            throw new AssistantUnavailableException("Cannot reach Ollama at " + settings.baseUrl()
                    + ". Is it running? (" + e.getMostSpecificCause().getMessage() + ")", e);
        }
        if (response == null || !response.has("message")) {
            throw new AssistantUnavailableException("Ollama returned an unexpected response");
        }
        return toReply(response);
    }

    private List<Map<String, Object>> toOllamaMessages(String systemPrompt, List<ChatMessage> messages) {
        List<Map<String, Object>> out = new ArrayList<>();
        out.add(Map.of("role", "system", "content", systemPrompt));
        for (ChatMessage m : messages) {
            Map<String, Object> msg = new LinkedHashMap<>();
            switch (m.role()) {
                case USER -> {
                    msg.put("role", "user");
                    msg.put("content", m.content());
                }
                case ASSISTANT -> {
                    msg.put("role", "assistant");
                    msg.put("content", m.content());
                    if (!m.toolCalls().isEmpty()) {
                        msg.put("tool_calls", m.toolCalls().stream()
                                .map(c -> Map.of("function", Map.of("name", c.name(), "arguments", c.arguments())))
                                .toList());
                    }
                }
                case TOOL -> {
                    msg.put("role", "tool");
                    msg.put("tool_name", m.toolCall().name());
                    msg.put("content", m.content());
                }
            }
            out.add(msg);
        }
        return out;
    }

    private static Map<String, Object> toOllamaTool(ToolSpec tool) {
        return Map.of("type", "function", "function", Map.of(
                "name", tool.name(),
                "description", tool.description(),
                "parameters", tool.parameters()));
    }

    @SuppressWarnings("unchecked")
    private ModelReply toReply(JsonNode response) {
        JsonNode message = response.get("message");
        List<ToolCall> calls = new ArrayList<>();
        JsonNode toolCalls = message.get("tool_calls");
        if (toolCalls != null && toolCalls.isArray()) {
            for (JsonNode call : toolCalls) {
                JsonNode function = call.get("function");
                if (function == null || !function.hasNonNull("name")) continue;
                JsonNode args = function.get("arguments");
                Map<String, Object> arguments;
                if (args == null || args.isNull()) {
                    arguments = Map.of();
                } else if (args.isString()) {
                    // Some models put the arguments in a JSON string instead of an object.
                    arguments = parseArguments(args.asString());
                } else {
                    arguments = json.convertValue(args, Map.class);
                }
                calls.add(new ToolCall("call_" + UUID.randomUUID(), function.get("name").asString(), arguments));
            }
        }
        String content = message.hasNonNull("content") ? message.get("content").asString() : "";
        return new ModelReply(content.strip(), calls,
                response.path("prompt_eval_count").asLong(0), response.path("eval_count").asLong(0));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseArguments(String raw) {
        try {
            Object parsed = json.readValue(raw, Object.class);
            return parsed instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
        } catch (RuntimeException e) {
            return Map.of();
        }
    }

    private String ollamaError(String body) {
        try {
            JsonNode node = json.readTree(body);
            if (node.hasNonNull("error")) return node.get("error").asString();
        } catch (RuntimeException ignored) {
            // not JSON
        }
        return body;
    }

    /** Whether Ollama is running and has the configured model pulled. */
    public boolean isModelAvailable() {
        try {
            JsonNode tags = http.get().uri("/api/tags").retrieve().body(JsonNode.class);
            if (tags == null) return false;
            for (JsonNode model : tags.path("models")) {
                String name = model.path("name").asString("");
                if (name.equals(settings.model()) || name.equals(settings.model() + ":latest")) return true;
            }
            return false;
        } catch (RestClientException e) {
            return false;
        }
    }
}
