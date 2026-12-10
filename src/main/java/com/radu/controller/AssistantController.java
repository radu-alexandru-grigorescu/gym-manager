package com.radu.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.radu.assistant.AssistantService;
import com.radu.assistant.model.AssistantModel;
import com.radu.assistant.model.ChatMessage;
import com.radu.assistant.model.OllamaAssistantModel;
import com.radu.exception.BadResourceException;

/**
 * The AI assistant. The client keeps the conversation and sends it whole with each question;
 * nothing is stored on the server.
 */
@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    static final int MAX_MESSAGES = 40;
    static final int MAX_LENGTH = 2000;

    private final AssistantService assistant;
    private final AssistantModel model;

    public AssistantController(AssistantService assistant, AssistantModel model) {
        this.assistant = assistant;
        this.model = model;
    }

    /** @param role "user" or "assistant" */
    public record Message(String role, String content) {
    }

    public record ChatRequest(List<Message> messages) {
    }

    @PostMapping("/chat")
    public AssistantService.Answer chat(@RequestBody ChatRequest request) throws BadResourceException {
        return assistant.answer(toConversation(request));
    }

    /** Which model answers, and whether it is ready (for Ollama: running, with the model pulled). */
    @GetMapping("/status")
    public Map<String, Object> status() {
        boolean available = !(model instanceof OllamaAssistantModel ollama) || ollama.isModelAvailable();
        return Map.of("model", model.name(), "available", available);
    }

    static List<ChatMessage> toConversation(ChatRequest request) throws BadResourceException {
        List<Message> messages = request == null ? null : request.messages();
        if (messages == null || messages.isEmpty()) throw new BadResourceException("messages: must not be empty");
        if (messages.size() > MAX_MESSAGES) {
            throw new BadResourceException("messages: at most " + MAX_MESSAGES + " per conversation; start a new one");
        }
        if (!"user".equals(messages.getLast().role())) {
            throw new BadResourceException("messages: the last message must be from the user");
        }
        List<ChatMessage> conversation = new ArrayList<>();
        for (Message m : messages) {
            if (m == null || m.content() == null || m.content().isBlank()) {
                throw new BadResourceException("messages: content must not be empty");
            }
            if (m.content().length() > MAX_LENGTH) {
                throw new BadResourceException("messages: at most " + MAX_LENGTH + " characters per message");
            }
            switch (String.valueOf(m.role())) {
                case "user" -> conversation.add(ChatMessage.user(m.content()));
                case "assistant" -> conversation.add(ChatMessage.assistant(m.content()));
                default -> throw new BadResourceException("messages: role must be 'user' or 'assistant'");
            }
        }
        return conversation;
    }
}
