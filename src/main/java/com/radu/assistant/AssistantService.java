package com.radu.assistant;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.radu.assistant.model.AssistantModel;
import com.radu.assistant.model.ChatMessage;
import com.radu.assistant.model.ModelReply;
import com.radu.assistant.model.ToolCall;

/**
 * Answers one question: sends the conversation to the model, runs the tools it asks for, sends the
 * results back, and repeats until the model answers in text or the step limit is reached.
 */
@Service
public class AssistantService {

    private static final Logger log = LoggerFactory.getLogger(AssistantService.class);

    static final String GAVE_UP = "Sorry, I couldn't finish working that out. Try asking in a simpler way.";
    static final String EMPTY_ANSWER = "Sorry, I don't have an answer for that.";

    private final AssistantModel model;
    private final GymTools tools;
    private final Clock clock;
    private final int maxSteps;

    public AssistantService(AssistantModel model, GymTools tools, Clock clock, AssistantProperties properties) {
        this.model = model;
        this.tools = tools;
        this.clock = clock;
        this.maxSteps = properties.maxSteps();
    }

    /** A tool the model called while answering, for the UI and for evals. */
    public record ToolStep(String name, Map<String, Object> arguments, boolean error, long durationMs) {
    }

    /**
     * @param answer       the reply to show
     * @param toolSteps    tools called, in order
     * @param model        which model answered, e.g. "ollama/qwen3:8b"
     * @param durationMs   wall-clock time for the whole answer
     * @param inputTokens  prompt tokens over all model turns (as reported by the provider)
     * @param outputTokens generated tokens over all model turns
     * @param completed    false when the step limit was hit
     */
    public record Answer(String answer, List<ToolStep> toolSteps, String model, long durationMs,
                         long inputTokens, long outputTokens, boolean completed) {
    }

    /** @param conversation earlier USER/ASSISTANT messages, ending with the new USER question */
    public Answer answer(List<ChatMessage> conversation) {
        long started = System.currentTimeMillis();
        String system = systemPrompt(LocalDate.now(clock));
        List<ChatMessage> messages = new ArrayList<>(conversation);
        List<ToolStep> steps = new ArrayList<>();
        long inputTokens = 0;
        long outputTokens = 0;

        for (int turn = 0; turn < maxSteps; turn++) {
            ModelReply reply = model.chat(system, messages, tools.specs());
            inputTokens += reply.inputTokens();
            outputTokens += reply.outputTokens();

            if (!reply.wantsTools()) {
                String text = reply.text().isBlank() ? EMPTY_ANSWER : reply.text();
                return new Answer(text, steps, model.name(), System.currentTimeMillis() - started,
                        inputTokens, outputTokens, true);
            }

            messages.add(ChatMessage.assistant(reply.text(), reply.toolCalls()));
            for (ToolCall call : reply.toolCalls()) {
                long t0 = System.currentTimeMillis();
                GymTools.Result result = tools.execute(call);
                steps.add(new ToolStep(call.name(), call.arguments(), result.error(), System.currentTimeMillis() - t0));
                messages.add(ChatMessage.toolResult(call, result.json()));
            }
        }

        log.warn("Assistant hit the {}-step limit; tools called: {}", maxSteps,
                steps.stream().map(ToolStep::name).toList());
        return new Answer(GAVE_UP, steps, model.name(), System.currentTimeMillis() - started,
                inputTokens, outputTokens, false);
    }

    /**
     * Rules plus ready-made date ranges. Small models are unreliable at calendar arithmetic
     * ("last month", "this week"), so the common ranges are computed here instead.
     */
    static String systemPrompt(LocalDate today) {
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate lastMonthStart = monthStart.minusMonths(1);
        LocalDate lastMonthEnd = monthStart.minusDays(1);
        String weekday = today.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH);

        return """
                You are the front-desk assistant of a gym, built into its management app. Gym staff ask you \
                about members, subscriptions and revenue. Use the tools to look things up.

                Dates (yyyy-MM-dd):
                - today: %s (%s)
                - this week: %s to %s
                - this month: %s to %s
                - last month: %s to %s
                - this year: %s to %s

                Rules:
                - Answer only from tool results. Never invent members, numbers or dates. If a tool finds \
                nothing, say so.
                - You can only look things up. You cannot create, change, renew or delete anything. If asked to, \
                say that staff can do it on the Members or Subscriptions screen.
                - To answer about a specific person, find them with search_members first; use get_member for \
                their history.
                - If a question is ambiguous (for example two members with the same name), say what you found \
                and ask which one they mean.
                - Reply in the language the user writes in (English or Romanian). Be brief: one or two \
                sentences, or a short list. Money is in RON. Write dates as dd.MM.yyyy.
                """.formatted(
                today, weekday,
                weekStart, weekStart.plusDays(6),
                monthStart, today.with(TemporalAdjusters.lastDayOfMonth()),
                lastMonthStart, lastMonthEnd,
                today.withDayOfYear(1), today.with(TemporalAdjusters.lastDayOfYear()));
    }
}
