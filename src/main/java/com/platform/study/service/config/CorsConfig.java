package com.platform.study.service.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Lets the browser frontend call this service directly during local development.
 * Behind the API gateway, CORS should be handled there instead; set CORS_ALLOWED_ORIGINS accordingly.
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Value("${fc.cors.allowed-origins:http://localhost:5173}")
    private String[] allowedOrigins;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "OPTIONS")
                .allowedHeaders("Content-Type", "X-User-Id", "Authorization");
    }
}
