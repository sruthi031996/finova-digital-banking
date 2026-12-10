package com.finova.banking.security.dto;

import jakarta.validation.constraints.*;

public record RefreshTokenRequest(

        @NotBlank(message = "Refresh token is required") @Size(max = 512) String refreshToken

) {
}