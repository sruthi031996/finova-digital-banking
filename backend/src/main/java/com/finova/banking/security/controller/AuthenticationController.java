package com.finova.banking.security.controller;

import com.finova.banking.common.response.ApiResponse;

import com.finova.banking.security.dto.AuthenticationResponse;
import com.finova.banking.security.dto.RegisterRequest;
import com.finova.banking.security.dto.LoginRequest;
import com.finova.banking.security.dto.RefreshTokenRequest;
import com.finova.banking.security.dto.LogoutRequest;
import com.finova.banking.security.dto.ChangePasswordRequest;
import com.finova.banking.security.dto.UserResponse;

import com.finova.banking.security.principal.FinovaUserPrincipal;
import com.finova.banking.security.service.AuthenticationService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthenticationController {

    private final AuthenticationService authenticationService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthenticationResponse>> register(
            @Valid @RequestBody RegisterRequest request) {

        AuthenticationResponse response = authenticationService.register(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        "Registration completed successfully",
                        response));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthenticationResponse>> login(
            @Valid @RequestBody LoginRequest request) {

        AuthenticationResponse response = authenticationService.login(request);

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        "Login successful",
                        response));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthenticationResponse>> refresh(
            @Valid @RequestBody RefreshTokenRequest request) {

        AuthenticationResponse response = authenticationService.refresh(request);

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        "Token refreshed successfully",
                        response));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @AuthenticationPrincipal FinovaUserPrincipal principal,
            @Valid @RequestBody LogoutRequest request) {

        authenticationService.logout(
                principal.getUserId(),
                request);

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        "Logout successful",
                        null));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser(
            @AuthenticationPrincipal FinovaUserPrincipal principal) {

        UserResponse response = authenticationService.getCurrentUser(
                principal.getUserId());

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        "User retrieved successfully",
                        response));
    }

    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @AuthenticationPrincipal FinovaUserPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request) {

        authenticationService.changePassword(
                principal.getUserId(),
                request);

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        "Password changed successfully",
                        null));
    }
}