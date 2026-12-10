package com.finova.banking.security.jwt;

import com.finova.banking.security.config.JwtConfig;
import com.finova.banking.security.config.JwtProperties;
import com.finova.banking.security.entity.Role;
import com.finova.banking.security.entity.RoleName;
import com.finova.banking.security.entity.User;
import com.finova.banking.security.principal.FinovaUserPrincipal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.SecretKey;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;

    private JwtEncoder encoder;

    private JwtProperties properties;

    private FinovaUserPrincipal principal;

    private String generateSecret() {

        byte[] bytes = new byte[32];

        new SecureRandom().nextBytes(bytes);

        return Base64.getEncoder()
                .encodeToString(bytes);
    }

    @BeforeEach
    void setUp() {

        properties = new JwtProperties(
                generateSecret(),
                "finova-digital-banking",
                "finova-api",
                900);

        JwtConfig config = new JwtConfig();

        SecretKey key = config.jwtSecretKey(properties);

        encoder = config.jwtEncoder(key);

        JwtDecoder decoder = config.jwtDecoder(
                key,
                properties);

        jwtService = new JwtService(
                encoder,
                decoder,
                properties);

        User user = new User();

        user.setId(UUID.randomUUID());
        user.setEmail("emma@example.com");
        user.setPasswordHash("test-password-hash");

        Role role = new Role();

        role.setName(RoleName.CUSTOMER);

        user.addRole(role);

        principal = new FinovaUserPrincipal(user);
    }

    @Test
    void shouldGenerateAccessToken() {

        String token = jwtService.generateAccessToken(
                principal);

        assertThat(token).isNotBlank();

        assertThat(token.split("\\.")).hasSize(3);
    }

    @Test
    void shouldValidateGeneratedToken() {

        String token = jwtService.generateAccessToken(
                principal);

        assertThat(jwtService.isTokenValid(token))
                .isTrue();
    }

    @Test
    void shouldExtractUserId() {

        String token = jwtService.generateAccessToken(
                principal);

        assertThat(jwtService.extractUserId(token))
                .isEqualTo(principal.getUserId());
    }

    @Test
    void shouldContainCorrectIssuer() {

        Jwt jwt = jwtService.validateToken(
                jwtService.generateAccessToken(principal));

        assertThat(jwt.getClaimAsString("iss"))
                .isEqualTo(properties.issuer());
    }

    @Test
    void shouldContainCorrectAudience() {

        Jwt jwt = jwtService.validateToken(
                jwtService.generateAccessToken(principal));

        assertThat(jwt.getAudience())
                .containsExactly("finova-api");
    }

    @Test
    void shouldContainCustomerRole() {

        Jwt jwt = jwtService.validateToken(
                jwtService.generateAccessToken(principal));

        assertThat(jwt.getClaimAsStringList("roles"))
                .containsExactly("ROLE_CUSTOMER");
    }

    @Test
    void shouldContainAccessTokenType() {

        Jwt jwt = jwtService.validateToken(
                jwtService.generateAccessToken(principal));

        assertThat(jwt.getClaimAsString("token_type"))
                .isEqualTo("access");
    }

    @Test
    void shouldExpireAfter15Minutes() {

        Jwt jwt = jwtService.validateToken(
                jwtService.generateAccessToken(principal));

        assertThat(jwt.getExpiresAt())
                .isEqualTo(
                        jwt.getIssuedAt().plusSeconds(900));
    }

    @Test
    void shouldGenerateUniqueTokenIds() {

        Jwt first = jwtService.validateToken(
                jwtService.generateAccessToken(principal));

        Jwt second = jwtService.validateToken(
                jwtService.generateAccessToken(principal));

        assertThat(first.getId())
                .isNotEqualTo(second.getId());
    }

    @Test
    void shouldNotExposeSensitiveInformation() {

        Jwt jwt = jwtService.validateToken(
                jwtService.generateAccessToken(principal));

        assertThat(jwt.getClaims())
                .doesNotContainKeys(
                        "password",
                        "passwordHash",
                        "email",
                        "refreshToken");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "invalid-token" })
    void shouldRejectInvalidToken(String token) {

        assertThat(jwtService.isTokenValid(token))
                .isFalse();
    }

    @Test
    void shouldRejectTamperedToken() {

        String token = jwtService.generateAccessToken(
                principal);

        String[] parts = token.split("\\.");

        String signature = parts[2];

        char replacement = signature.charAt(0) == 'A' ? 'B' : 'A';

        String tamperedToken = parts[0] + "."
                + parts[1] + "."
                + replacement
                + signature.substring(1);

        assertThat(jwtService.isTokenValid(tamperedToken))
                .isFalse();
    }

    @Test
    void shouldRejectTokenSignedWithDifferentKey() {

        JwtConfig config = new JwtConfig();

        JwtProperties otherProperties = new JwtProperties(
                generateSecret(),
                properties.issuer(),
                properties.audience(),
                900);

        SecretKey otherKey = config.jwtSecretKey(otherProperties);

        JwtService otherService = new JwtService(
                config.jwtEncoder(otherKey),
                config.jwtDecoder(
                        otherKey,
                        otherProperties),
                otherProperties);

        String token = otherService.generateAccessToken(
                principal);

        assertThat(jwtService.isTokenValid(token))
                .isFalse();
    }

    @Test
    void shouldRejectExpiredToken() {

        String token = createToken(
                properties.issuer(),
                properties.audience(),
                Instant.now().minusSeconds(120),
                "access");

        assertThat(jwtService.isTokenValid(token))
                .isFalse();
    }

    @Test
    void shouldRejectIncorrectIssuer() {

        String token = createToken(
                "unknown-issuer",
                properties.audience(),
                Instant.now().plusSeconds(900),
                "access");

        assertThat(jwtService.isTokenValid(token))
                .isFalse();
    }

    @Test
    void shouldRejectIncorrectAudience() {

        String token = createToken(
                properties.issuer(),
                "unknown-api",
                Instant.now().plusSeconds(900),
                "access");

        assertThat(jwtService.isTokenValid(token))
                .isFalse();
    }

    @Test
    void shouldRejectIncorrectTokenType() {

        String token = createToken(
                properties.issuer(),
                properties.audience(),
                Instant.now().plusSeconds(900),
                "refresh");

        assertThat(jwtService.isTokenValid(token))
                .isFalse();
    }

    @Test
    void shouldReturnConfiguredExpiration() {

        assertThat(jwtService.getAccessTokenExpiration())
                .isEqualTo(900);
    }

    private String createToken(
            String issuer,
            String audience,
            Instant expiration,
            String tokenType) {

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(audience))
                .subject(principal.getUserId().toString())
                .issuedAt(Instant.now().minusSeconds(180))
                .expiresAt(expiration)
                .id(UUID.randomUUID().toString())
                .claim("token_type", tokenType)
                .build();

        return encoder.encode(
                JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256)
                                .build(),
                        claims))
                .getTokenValue();
    }
}