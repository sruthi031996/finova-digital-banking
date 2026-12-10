package com.finova.banking.security.dto;

import jakarta.validation.constraints.*;

public record ChangePasswordRequest(

        @NotBlank(message = "Current password is required") @Size(max = 72) String currentPassword,

        @NotBlank(message = "New password is required") @Size(min = 12, max = 72, message = "New password must contain 12 to 72 characters") String newPassword

) {
}