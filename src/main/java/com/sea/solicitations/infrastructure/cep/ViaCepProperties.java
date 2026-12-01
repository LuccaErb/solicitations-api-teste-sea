package com.sea.solicitations.infrastructure.cep;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.viacep")
public record ViaCepProperties(String baseUrl, Duration timeout) {

    public ViaCepProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "https://viacep.com.br/ws";
        }
        if (timeout == null) {
            timeout = Duration.ofSeconds(3);
        }
    }
}
