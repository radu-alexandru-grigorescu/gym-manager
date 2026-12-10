package com.radu.configuration;

import java.text.SimpleDateFormat;
import java.util.TimeZone;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring MVC configuration for the JSON API used by the React frontend (see /frontend).
 */
@Configuration
public class WebMVCConfig {

    /**
     * JSON dates: "yyyy-MM-dd" in the server's timezone, both ways.
     * (Jackson's default is a full ISO timestamp in UTC, which can shift a date by a day.)
     */
    @Bean
    public JsonMapperBuilderCustomizer dateOnlyJson() {
        return builder -> {
            SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");
            format.setTimeZone(TimeZone.getDefault());
            builder.defaultDateFormat(format).defaultTimeZone(TimeZone.getDefault());
        };
    }
}
