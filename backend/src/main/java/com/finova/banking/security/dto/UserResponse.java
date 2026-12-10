package com.finova.banking.security.dto;

import com.finova.banking.security.entity.RoleName;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record UserResponse(

        UUID id,
        UUID customerId,
        String email,
        Set<RoleName> roles,
        boolean enabled,
        Instant createdAt

) {
}