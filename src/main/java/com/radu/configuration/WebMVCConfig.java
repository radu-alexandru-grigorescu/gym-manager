package com.radu.configuration;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.TimeZone;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC configuration for the JSON API used by the React frontend (see /frontend).
 */
@Configuration
public class WebMVCConfig implements WebMvcConfigurer {

    /**
     * JSON dates: "yyyy-MM-dd" in the server's timezone, both ways.
     * (Jackson's default is epoch millis out and UTC parsing in, which can shift a date by a day.)
     */
    @Override
    public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        for (HttpMessageConverter<?> converter : converters) {
            if (converter instanceof MappingJackson2HttpMessageConverter) {
                SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");
                format.setTimeZone(TimeZone.getDefault());
                ((MappingJackson2HttpMessageConverter) converter).getObjectMapper()
                        .setDateFormat(format)
                        .setTimeZone(TimeZone.getDefault());
            }
        }
    }
}
