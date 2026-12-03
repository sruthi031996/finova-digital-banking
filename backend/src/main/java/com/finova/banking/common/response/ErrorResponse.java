
package com.finova.banking.common.response;

import java.time.Instant;
import java.util.Map;
import java.util.List;

public record ErrorResponse(

        boolean success,
        int status,
        String errorCode,
        String message,
        String path,
        Instant timestamp,
        Map<String, List<String>> errors

) {

    public static ErrorResponse of(
            int status,
            String errorCode,
            String message,
            String path) {
        return new ErrorResponse(
                false,
                status,
                errorCode,
                message,
                path,
                Instant.now(),
                Map.of());
    }

    public static ErrorResponse withValidationErrors(
            int status,
            String errorCode,
            String message,
            String path,
            Map<String, List<String>> errors) {
        return new ErrorResponse(
                false,
                status,
                errorCode,
                message,
                path,
                Instant.now(),
                errors);
    }
}
