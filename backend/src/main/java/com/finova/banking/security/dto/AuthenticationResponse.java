package com.finova.banking.security.dto;

public record AuthenticationResponse(

        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        UserResponse user

) {
}