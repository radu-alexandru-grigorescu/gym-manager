package com.radu.assistant;

import java.time.Clock;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import com.radu.assistant.model.AssistantModel;
import com.radu.assistant.model.OllamaAssistantModel;

import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableConfigurationProperties(AssistantProperties.class)
public class AssistantConfig {

    /** "Today" for the assistant; tests replace it with a fixed clock. */
    @Bean
    @ConditionalOnMissingBean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    @ConditionalOnMissingBean(AssistantModel.class)
    public OllamaAssistantModel ollamaAssistantModel(AssistantProperties properties, ObjectMapper json) {
        return new OllamaAssistantModel(properties.ollama(), RestClient.builder(), json);
    }
}
