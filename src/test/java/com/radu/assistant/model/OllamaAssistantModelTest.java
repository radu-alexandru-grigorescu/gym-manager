package com.radu.assistant.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import com.radu.assistant.AssistantProperties;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** Runs the adapter against a minimal fake Ollama server. */
class OllamaAssistantModelTest {

    final ObjectMapper json = JsonMapper.builder().build();
    final AtomicReference<String> lastRequest = new AtomicReference<>();
    final AtomicReference<String> nextResponse = new AtomicReference<>();
    final AtomicReference<Integer> nextStatus = new AtomicReference<>(200);
    HttpServer server;
    OllamaAssistantModel model;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/chat", exchange -> {
            lastRequest.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = nextResponse.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(nextStatus.get(), body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        String url = "http://127.0.0.1:" + server.getAddress().getPort();
        model = new OllamaAssistantModel(
                new AssistantProperties.Ollama(url, "test-model:9b", false, 4096, Duration.ofSeconds(5)),
                RestClient.builder(), json);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    static final List<ToolSpec> TOOLS = List.of(new ToolSpec("list_expiring", "Members expiring soon",
            Map.of("type", "object", "properties", Map.of("days", Map.of("type", "integer")), "required", List.of())));

    @Test
    void sendsSystemPromptHistoryToolResultsAndSettings() {
        nextResponse.set("{\"message\":{\"role\":\"assistant\",\"content\":\"Done.\"},"
                + "\"prompt_eval_count\":321,\"eval_count\":12}");
        ToolCall call = new ToolCall("c1", "list_expiring", Map.of("days", 7));

        ModelReply reply = model.chat("SYSTEM", List.of(
                ChatMessage.user("Who expires?"),
                ChatMessage.assistant("", List.of(call)),
                ChatMessage.toolResult(call, "{\"count\":1}")), TOOLS);

        assertThat(reply.text()).isEqualTo("Done.");
        assertThat(reply.wantsTools()).isFalse();
        assertThat(reply.inputTokens()).isEqualTo(321);
        assertThat(reply.outputTokens()).isEqualTo(12);

        JsonNode sent = json.readTree(lastRequest.get());
        assertThat(sent.get("model").asString()).isEqualTo("test-model:9b");
        assertThat(sent.get("stream").asBoolean()).isFalse();
        assertThat(sent.get("think").asBoolean()).isFalse();
        assertThat(sent.at("/options/num_ctx").asInt()).isEqualTo(4096);
        assertThat(sent.at("/tools/0/type").asString()).isEqualTo("function");
        assertThat(sent.at("/tools/0/function/name").asString()).isEqualTo("list_expiring");

        JsonNode messages = sent.get("messages");
        assertThat(messages).hasSize(4);
        assertThat(messages.at("/0/role").asString()).isEqualTo("system");
        assertThat(messages.at("/0/content").asString()).isEqualTo("SYSTEM");
        assertThat(messages.at("/2/tool_calls/0/function/name").asString()).isEqualTo("list_expiring");
        assertThat(messages.at("/2/tool_calls/0/function/arguments/days").asInt()).isEqualTo(7);
        assertThat(messages.at("/3/role").asString()).isEqualTo("tool");
        assertThat(messages.at("/3/tool_name").asString()).isEqualTo("list_expiring");
        assertThat(messages.at("/3/content").asString()).isEqualTo("{\"count\":1}");
    }

    @Test
    void parsesToolCallsWithObjectOrStringArguments() {
        nextResponse.set("{\"message\":{\"role\":\"assistant\",\"content\":\"\",\"tool_calls\":["
                + "{\"function\":{\"name\":\"list_expiring\",\"arguments\":{\"days\":14}}},"
                + "{\"function\":{\"name\":\"revenue_summary\",\"arguments\":\"{\\\"from\\\":\\\"2026-11-01\\\"}\"}}"
                + "]}}");

        ModelReply reply = model.chat("S", List.of(ChatMessage.user("q")), TOOLS);

        assertThat(reply.toolCalls()).hasSize(2);
        assertThat(reply.toolCalls().get(0).name()).isEqualTo("list_expiring");
        assertThat(reply.toolCalls().get(0).arguments()).containsEntry("days", 14);
        assertThat(reply.toolCalls().get(1).arguments()).containsEntry("from", "2026-11-01");
        assertThat(reply.toolCalls().get(0).id()).isNotEqualTo(reply.toolCalls().get(1).id());
    }

    @Test
    void ollamaErrorsBecomeAssistantUnavailable() {
        nextStatus.set(404);
        nextResponse.set("{\"error\":\"model 'test-model:9b' not found\"}");
        assertThatThrownBy(() -> model.chat("S", List.of(ChatMessage.user("q")), TOOLS))
                .isInstanceOf(AssistantUnavailableException.class)
                .hasMessageContaining("404")
                .hasMessageContaining("not found");
    }

    @Test
    void unreachableOllamaBecomesAssistantUnavailable() {
        server.stop(0);
        assertThatThrownBy(() -> model.chat("S", List.of(ChatMessage.user("q")), TOOLS))
                .isInstanceOf(AssistantUnavailableException.class)
                .hasMessageContaining("Cannot reach Ollama");
    }
}
