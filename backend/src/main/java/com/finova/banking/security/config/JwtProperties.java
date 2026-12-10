package com.finova.banking.security.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "finova.security.jwt")
public record JwtProperties(

        String secret,
        String issuer,
        String audience,
        long accessTokenExpiration

) {
}