package com.finova.banking.security.service;

import java.util.UUID;

public record IssuedRefreshToken(
        UUID userId,
        String rawToken) {

    @Override
    public String toString() {
        return "IssuedRefreshToken[userId="
                + userId
                + ", rawToken=REDACTED]";
    }
}