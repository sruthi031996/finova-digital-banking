
package com.finova.banking.common.exception;

import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;

import lombok.extern.slf4j.Slf4j;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.finova.banking.security.exception.InvalidCredentialsException;
import com.finova.banking.security.exception.InvalidRefreshTokenException;
import org.springframework.security.access.AccessDeniedException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

        @ExceptionHandler(ResourceNotFoundException.class)
        public ResponseEntity<com.finova.banking.common.response.ErrorResponse> handleResourceNotFound(
                        ResourceNotFoundException ex,
                        HttpServletRequest request) {

                return buildResponse(
                                HttpStatus.NOT_FOUND,
                                "RESOURCE_NOT_FOUND",
                                ex.getMessage(),
                                request);
        }

        @ExceptionHandler(DuplicateResourceException.class)
        public ResponseEntity<com.finova.banking.common.response.ErrorResponse> handleDuplicateResource(
                        DuplicateResourceException ex,
                        HttpServletRequest request) {

                return buildResponse(
                                HttpStatus.CONFLICT,
                                "DUPLICATE_RESOURCE",
                                ex.getMessage(),
                                request);
        }

        @ExceptionHandler(BusinessRuleException.class)
        public ResponseEntity<com.finova.banking.common.response.ErrorResponse> handleBusinessRule(
                        BusinessRuleException ex,
                        HttpServletRequest request) {

                return buildResponse(
                                HttpStatus.BAD_REQUEST,
                                "BUSINESS_RULE_VIOLATION",
                                ex.getMessage(),
                                request);
        }

        @ExceptionHandler({
                        VersionConflictException.class,
                        OptimisticLockException.class,
                        OptimisticLockingFailureException.class
        })
        public ResponseEntity<com.finova.banking.common.response.ErrorResponse> handleOptimisticLock(
                        Exception ex,
                        HttpServletRequest request) {

                return buildResponse(
                                HttpStatus.CONFLICT,
                                "OPTIMISTIC_LOCK_CONFLICT",
                                "The resource has been modified. Refresh and retry.",
                                request);
        }

        @ExceptionHandler(MethodArgumentNotValidException.class)
        public ResponseEntity<com.finova.banking.common.response.ErrorResponse> handleValidation(
                        MethodArgumentNotValidException ex,
                        HttpServletRequest request) {

                Map<String, List<String>> errors = new LinkedHashMap<>();

                ex.getBindingResult().getFieldErrors()
                                .forEach(error -> errors.computeIfAbsent(
                                                error.getField(),
                                                key -> new ArrayList<>()).add(error.getDefaultMessage()));

                var response = com.finova.banking.common.response.ErrorResponse
                                .withValidationErrors(
                                                HttpStatus.BAD_REQUEST.value(),
                                                "VALIDATION_FAILED",
                                                "Request validation failed",
                                                request.getRequestURI(),
                                                errors);

                return ResponseEntity.badRequest().body(response);
        }

        @ExceptionHandler(HttpMessageNotReadableException.class)
        public ResponseEntity<com.finova.banking.common.response.ErrorResponse> handleInvalidRequest(
                        HttpMessageNotReadableException ex,
                        HttpServletRequest request) {

                return buildResponse(
                                HttpStatus.BAD_REQUEST,
                                "INVALID_REQUEST",
                                "Request body contains invalid or malformed data",
                                request);
        }

        @ExceptionHandler(DataIntegrityViolationException.class)
        public ResponseEntity<com.finova.banking.common.response.ErrorResponse> handleDataIntegrity(
                        DataIntegrityViolationException ex,
                        HttpServletRequest request) {

                log.warn("Database constraint violation at {}",
                                request.getRequestURI());

                return buildResponse(
                                HttpStatus.CONFLICT,
                                "DATA_INTEGRITY_VIOLATION",
                                "The request violates a database constraint",
                                request);
        }

        @ExceptionHandler(MethodArgumentTypeMismatchException.class)
        public ResponseEntity<com.finova.banking.common.response.ErrorResponse> handleTypeMismatch(
                        MethodArgumentTypeMismatchException ex,
                        HttpServletRequest request) {

                return buildResponse(
                                HttpStatus.BAD_REQUEST,
                                "INVALID_PARAMETER",
                                "Invalid value for parameter: " + ex.getName(),
                                request);
        }

        @ExceptionHandler(Exception.class)
        public ResponseEntity<com.finova.banking.common.response.ErrorResponse> handleUnexpectedException(
                        Exception ex,
                        HttpServletRequest request) {

                // Preserve HTTP errors generated by Spring MVC.
                if (ex instanceof org.springframework.web.ErrorResponse springError) {

                        int status = springError.getStatusCode().value();

                        var response = com.finova.banking.common.response.ErrorResponse.of(
                                        status,
                                        "HTTP_" + status,
                                        "The request could not be processed",
                                        request.getRequestURI());

                        return ResponseEntity
                                        .status(springError.getStatusCode())
                                        .headers(springError.getHeaders())
                                        .body(response);
                }

                log.error("Unexpected exception at {}",
                                request.getRequestURI(), ex);

                return buildResponse(
                                HttpStatus.INTERNAL_SERVER_ERROR,
                                "INTERNAL_SERVER_ERROR",
                                "An unexpected error occurred",
                                request);
        }

        @ExceptionHandler(InvalidCredentialsException.class)
        public ResponseEntity<com.finova.banking.common.response.ErrorResponse> handleInvalidCredentials(
                        InvalidCredentialsException ex,
                        HttpServletRequest request) {

                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                                .body(
                                                com.finova.banking.common.response.ErrorResponse.of(
                                                                401,
                                                                "INVALID_CREDENTIALS",
                                                                ex.getMessage(),
                                                                request.getRequestURI()));
        }

        @ExceptionHandler(InvalidRefreshTokenException.class)
        public ResponseEntity<com.finova.banking.common.response.ErrorResponse> handleInvalidRefreshToken(
                        InvalidRefreshTokenException ex,
                        HttpServletRequest request) {

                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                                .body(
                                                com.finova.banking.common.response.ErrorResponse.of(
                                                                401,
                                                                "INVALID_REFRESH_TOKEN",
                                                                "Invalid or expired refresh token",
                                                                request.getRequestURI()));
        }

        @ExceptionHandler(AccessDeniedException.class)
        public ResponseEntity<com.finova.banking.common.response.ErrorResponse> handleAccessDenied(
                        AccessDeniedException ex,
                        HttpServletRequest request) {

                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                                .body(
                                                com.finova.banking.common.response.ErrorResponse.of(
                                                                403,
                                                                "ACCESS_DENIED",
                                                                "You do not have permission to access this resource",
                                                                request.getRequestURI()));
        }

        private ResponseEntity<com.finova.banking.common.response.ErrorResponse> buildResponse(
                        HttpStatus status,
                        String errorCode,
                        String message,
                        HttpServletRequest request) {

                var response = com.finova.banking.common.response.ErrorResponse.of(
                                status.value(),
                                errorCode,
                                message,
                                request.getRequestURI());

                return ResponseEntity.status(status).body(response);
        }
}
