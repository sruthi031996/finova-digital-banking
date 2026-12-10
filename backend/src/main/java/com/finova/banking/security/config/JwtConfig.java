package com.finova.banking.security.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import java.util.Base64;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {

    @Bean
    public SecretKey jwtSecretKey(JwtProperties properties) {

        byte[] keyBytes;

        try {

            keyBytes = Base64.getDecoder()
                    .decode(properties.secret());

        } catch (IllegalArgumentException | NullPointerException ex) {

            throw new IllegalStateException(
                    "JWT secret must be valid Base64");
        }

        if (keyBytes.length != 32) {

            throw new IllegalStateException(
                    "JWT secret must contain exactly 32 bytes");
        }

        return new SecretKeySpec(
                keyBytes,
                "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {

        return new NimbusJwtEncoder(
                new ImmutableSecret<>(jwtSecretKey));
    }

    @Bean
    public JwtDecoder jwtDecoder(
            SecretKey jwtSecretKey,
            JwtProperties properties) {

        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        OAuth2TokenValidator<Jwt> issuerValidator = JwtValidators.createDefaultWithIssuer(
                properties.issuer());

        OAuth2TokenValidator<Jwt> audienceValidator = jwt -> {

            if (jwt.getAudience() != null
                    && jwt.getAudience().contains(
                            properties.audience())) {

                return OAuth2TokenValidatorResult.success();
            }

            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error(
                            "invalid_token",
                            "Invalid token audience",
                            null));
        };

        OAuth2TokenValidator<Jwt> claimsValidator = jwt -> {

            try {

                java.util.UUID.fromString(
                        jwt.getSubject());

                if (jwt.getExpiresAt() != null
                        && jwt.getIssuedAt() != null
                        && "access".equals(
                                jwt.getClaimAsString(
                                        "token_type"))) {

                    return OAuth2TokenValidatorResult.success();
                }

            } catch (IllegalArgumentException
                    | NullPointerException ex) {
                // Invalid subject.
            }

            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error(
                            "invalid_token",
                            "Invalid required token claims",
                            null));
        };

        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(
                        issuerValidator,
                        audienceValidator,
                        claimsValidator));

        return decoder;
    }
}