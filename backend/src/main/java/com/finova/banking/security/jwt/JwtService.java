package com.finova.banking.security.jwt;

import com.finova.banking.security.config.JwtProperties;
import com.finova.banking.security.principal.FinovaUserPrincipal;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtEncoder jwtEncoder;

    private final JwtDecoder jwtDecoder;

    private final JwtProperties jwtProperties;

    public String generateAccessToken(
            FinovaUserPrincipal principal) {

        Instant now = Instant.now();

        List<String> roles = principal.getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .sorted()
                .toList();

        JwtClaimsSet claims = JwtClaimsSet.builder()

                .issuer(jwtProperties.issuer())

                .audience(
                        List.of(jwtProperties.audience()))

                .subject(
                        principal.getUserId().toString())

                .issuedAt(now)

                .expiresAt(
                        now.plusSeconds(
                                jwtProperties.accessTokenExpiration()))

                .id(UUID.randomUUID().toString())

                .claim("roles", roles)

                .claim("token_type", "access")

                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(
                        header,
                        claims))
                .getTokenValue();
    }

    public Jwt validateToken(String token) {

        return jwtDecoder.decode(token);
    }

    public UUID extractUserId(String token) {

        Jwt jwt = validateToken(token);

        return UUID.fromString(jwt.getSubject());
    }

    public boolean isTokenValid(String token) {

        if (token == null || token.isBlank()) {
            return false;
        }

        try {

            validateToken(token);

            return true;

        } catch (JwtException | IllegalArgumentException ex) {

            return false;
        }
    }

    public long getAccessTokenExpiration() {

        return jwtProperties.accessTokenExpiration();
    }
}