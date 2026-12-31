package com.freshbulk.config;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;

/**
 * JWT & refresh cookie properties loaded from environment variables.
 * Fails fast on startup if JWT_SECRET is missing or shorter than 256 bits (32 bytes).
 */
@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    private String secret;
    private String issuer = "freshbulk";
    private String audience = "freshbulk-api";
    private long accessExpirationSeconds = 900L;
    private long refreshExpirationSeconds = 604800L;
    private CookieProperties cookie = new CookieProperties();

    @PostConstruct
    void validate() {
        if (!StringUtils.hasText(secret)) {
            throw new IllegalStateException(
                    "JWT_SECRET environment variable must be configured with at least 32 characters (256 bits)");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET must be at least 32 bytes long for HS256 cryptographic security");
        }
        if (accessExpirationSeconds <= 0 || refreshExpirationSeconds <= 0) {
            throw new IllegalStateException("Token expiration lifetimes must be positive");
        }
    }

    @Getter
    @Setter
    public static class CookieProperties {
        private String name = "freshbulk_refresh_token";
        private String path = "/api/v1/auth";
        private String domain = "";
        private boolean secure = false;
        private String sameSite = "Lax";
    }
}
