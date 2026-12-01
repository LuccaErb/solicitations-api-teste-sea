package com.sea.solicitations.infrastructure.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security.jwt")
public record JwtProperties(String secret, String issuer, Duration ttl) {

    public static final String ROLE_CLAIM = "role";

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.security.jwt.secret deve ter pelo menos 32 bytes (HS256).");
        }
        if (issuer == null || issuer.isBlank()) {
            issuer = "solicitations-api";
        }
        if (ttl == null) {
            ttl = Duration.ofHours(2);
        }
    }
}
