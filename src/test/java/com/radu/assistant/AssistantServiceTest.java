package com.radu.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.radu.assistant.model.AssistantModel;
import com.radu.assistant.model.ChatMessage;
import com.radu.assistant.model.ModelReply;
import com.radu.assistant.model.ToolCall;
import com.radu.assistant.model.ToolSpec;

class AssistantServiceTest {

    /** Returns scripted replies in order and records what it was sent. */
    static class ScriptedModel implements AssistantModel {
        final Deque<ModelReply> replies = new ArrayDeque<>();
        final List<List<ChatMessage>> received = new ArrayList<>();

        ScriptedModel then(ModelReply reply) {
            replies.add(reply);
            return this;
        }

        @Override public String name() { return "scripted"; }

        @Override
        public ModelReply chat(String systemPrompt, List<ChatMessage> messages, List<ToolSpec> tools) {
            received.add(List.copyOf(messages));
            // The last scripted reply repeats forever.
            return replies.size() == 1 ? replies.peek() : replies.poll();
        }
    }

    final GymTools tools = mock(GymTools.class);
    final Clock clock = Clock.fixed(LocalDate.of(2026, 12, 11).atStartOfDay(ZoneId.systemDefault()).toInstant(),
            ZoneId.systemDefault());

    AssistantService service(AssistantModel model, int maxSteps) {
        return new AssistantService(model, tools, clock, new AssistantProperties(maxSteps, null));
    }

    static ModelReply text(String s) {
        return new ModelReply(s, List.of(), 100, 20);
    }

    static ModelReply calls(ToolCall... calls) {
        return new ModelReply("", List.of(calls), 100, 10);
    }

    @Test
    void runsRequestedToolsAndSendsTheResultsBack() {
        ToolCall call = new ToolCall("c1", "list_expiring", Map.of("days", 7));
        when(tools.execute(call)).thenReturn(new GymTools.Result("{\"count\":1}", false));
        ScriptedModel model = new ScriptedModel().then(calls(call)).then(text("One member: Ana Pop."));

        AssistantService.Answer answer = service(model, 6).answer(List.of(ChatMessage.user("Who expires this week?")));

        assertThat(answer.answer()).isEqualTo("One member: Ana Pop.");
        assertThat(answer.completed()).isTrue();
        assertThat(answer.toolSteps()).extracting(AssistantService.ToolStep::name).containsExactly("list_expiring");
        assertThat(answer.inputTokens()).isEqualTo(200);
        assertThat(answer.outputTokens()).isEqualTo(30);

        // Second turn: question, the assistant's tool call, then the tool result.
        List<ChatMessage> second = model.received.get(1);
        assertThat(second).extracting(ChatMessage::role).containsExactly(
                ChatMessage.Role.USER, ChatMessage.Role.ASSISTANT, ChatMessage.Role.TOOL);
        assertThat(second.get(2).content()).isEqualTo("{\"count\":1}");
        assertThat(second.get(2).toolCall()).isEqualTo(call);
    }

    @Test
    void toolErrorsAreRecordedAndTheModelCanRecover() {
        ToolCall bad = new ToolCall("c1", "list_expiring", Map.of("days", "soon"));
        ToolCall good = new ToolCall("c2", "list_expiring", Map.of("days", 7));
        when(tools.execute(bad)).thenReturn(new GymTools.Result("{\"error\":\"must be a whole number\"}", true));
        when(tools.execute(good)).thenReturn(new GymTools.Result("{\"count\":0}", false));
        ScriptedModel model = new ScriptedModel().then(calls(bad)).then(calls(good)).then(text("Nobody."));

        AssistantService.Answer answer = service(model, 6).answer(List.of(ChatMessage.user("Expiring?")));

        assertThat(answer.answer()).isEqualTo("Nobody.");
        assertThat(answer.toolSteps()).extracting(AssistantService.ToolStep::error).containsExactly(true, false);
    }

    @Test
    void stopsAtTheStepLimit() {
        ToolCall call = new ToolCall("c1", "gym_overview", Map.of());
        when(tools.execute(any())).thenReturn(new GymTools.Result("{}", false));
        ScriptedModel model = new ScriptedModel().then(calls(call)); // keeps calling tools forever

        AssistantService.Answer answer = service(model, 3).answer(List.of(ChatMessage.user("Loop")));

        assertThat(answer.completed()).isFalse();
        assertThat(answer.answer()).isEqualTo(AssistantService.GAVE_UP);
        assertThat(model.received).hasSize(3);
        assertThat(answer.toolSteps()).hasSize(3);
    }

    @Test
    void emptyTextBecomesAPoliteNonAnswer() {
        ScriptedModel model = new ScriptedModel().then(text("   "));
        AssistantService.Answer answer = service(model, 6).answer(List.of(ChatMessage.user("?")));
        assertThat(answer.answer()).isEqualTo(AssistantService.EMPTY_ANSWER);
        verify(tools, never()).execute(any());
    }

    @Test
    void systemPromptGivesReadyMadeDateRanges() {
        String prompt = AssistantService.systemPrompt(LocalDate.of(2026, 12, 11)); // a Friday
        assertThat(prompt)
                .contains("today: 2026-12-11 (Friday)")
                .contains("this week: 2026-12-07 to 2026-12-13")
                .contains("this month: 2026-12-01 to 2026-12-31")
                .contains("last month: 2026-11-01 to 2026-11-30")
                .contains("this year: 2026-01-01 to 2026-12-31");
        // January: last month is in the previous year
        assertThat(AssistantService.systemPrompt(LocalDate.of(2027, 1, 5)))
                .contains("last month: 2026-12-01 to 2026-12-31");
    }
}
