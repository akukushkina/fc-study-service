package com.platform.study.service.config;

import io.netty.channel.ChannelOption;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;

@Configuration
public class WebClientConfig {

    @Value("${fc.deck-service.base.url}")
    private String baseUrl;

    @Value("${fc.deck-service.connect-timeout-ms:2000}")
    private int connectTimeoutMs;

    @Value("${fc.deck-service.response-timeout-ms:5000}")
    private long responseTimeoutMs;

    /**
     * Uses Spring Boot's auto-configured WebClient.Builder, which keeps Boot's Jackson codecs and
     * HTTP client observations (metrics, trace propagation).
     */
    @Bean
    public WebClient webClient(WebClient.Builder webClientBuilder) {
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, connectTimeoutMs)
                .responseTimeout(Duration.ofMillis(responseTimeoutMs));

        return webClientBuilder
                .baseUrl(baseUrl)
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }
}
