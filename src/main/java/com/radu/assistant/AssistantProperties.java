package com.radu.assistant;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings under "assistant." in application.properties.
 *
 * @param maxSteps how many model turns one question may take (each tool round is a turn);
 *                 stops a model that keeps calling tools from looping forever
 * @param ollama   the local model served by Ollama
 */
@ConfigurationProperties("assistant")
public record AssistantProperties(Integer maxSteps, Ollama ollama) {

    public AssistantProperties {
        maxSteps = maxSteps == null ? 6 : maxSteps;
        ollama = ollama == null ? new Ollama(null, null, null, null, null) : ollama;
    }

    /**
     * @param baseUrl       where Ollama listens
     * @param model         model tag, as in "ollama pull <model>"
     * @param think         for models that can reason before answering: true/false to turn it on or off;
     *                      unset sends nothing and keeps the model's default
     * @param contextLength tokens of context (Ollama's num_ctx); more needs more GPU memory
     * @param timeout       how long one model turn may take
     */
    public record Ollama(String baseUrl, String model, Boolean think, Integer contextLength, Duration timeout) {

        public Ollama {
            baseUrl = baseUrl == null ? "http://localhost:11434" : baseUrl;
            model = model == null ? "ornith:9b" : model;
            contextLength = contextLength == null ? 8192 : contextLength;
            timeout = timeout == null ? Duration.ofMinutes(3) : timeout;
        }
    }
}
