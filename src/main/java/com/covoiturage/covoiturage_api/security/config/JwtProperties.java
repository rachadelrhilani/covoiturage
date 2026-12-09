package com.covoiturage.covoiturage_api.security.config; 

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

@Configuration
@ConfigurationProperties(prefix = "application.security.jwt")
@Validated
@Getter
@Setter
public class JwtProperties {

    @NotBlank(message = "La variable d'environnement JWT_SECRET doit être définie")
    private String secretKey;

    private TokenConfig accessToken = new TokenConfig();
    private TokenConfig refreshToken = new TokenConfig();

    @Getter
    @Setter
    public static class TokenConfig {
        @Positive(message = "La durée d'expiration du token doit être strictement positive")
        private long expiration;
    }
}