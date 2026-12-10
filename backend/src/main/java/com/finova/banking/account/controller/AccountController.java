package com.finova.banking.account.controller;

import com.finova.banking.account.dto.AccountBalanceResponse;
import com.finova.banking.account.dto.AccountResponse;
import com.finova.banking.account.dto.CreateAccountRequest;
import com.finova.banking.account.dto.UpdateAccountStatusRequest;

import com.finova.banking.account.entity.AccountStatus;
import com.finova.banking.account.entity.AccountType;
import com.finova.banking.account.service.AccountService;

import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.response.ApiResponse;
import com.finova.banking.common.response.PagedResponse;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.net.URI;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('BANKER', 'ADMIN')")
public class AccountController {

    private final AccountService accountService;

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "accountNumber",
            "accountType",
            "balance",
            "status",
            "createdAt",
            "updatedAt");

    // ==============================
    // Create Account
    // ==============================

    @PostMapping
    @PreAuthorize("hasAnyRole('BANKER', 'ADMIN')")
    public ResponseEntity<ApiResponse<AccountResponse>> createAccount(
            @Valid @RequestBody CreateAccountRequest request) {

        AccountResponse account = accountService.createAccount(request);

        URI location = URI.create(
                "/api/v1/accounts/" + account.id());

        return ResponseEntity.created(location)
                .body(
                        ApiResponse.success(
                                "Account created successfully",
                                account));
    }

    // ==============================
    // Retrieve Account by ID
    // ==============================

    @GetMapping("/{id}")
    @PreAuthorize("@resourceAuthorization.canAccessAccount(authentication, #id)")
    public ResponseEntity<ApiResponse<AccountResponse>> getAccountById(
            @PathVariable UUID id) {

        AccountResponse account = accountService.getAccountById(id);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Account retrieved successfully",
                        account));
    }

    // ==============================
    // Retrieve Account by Number
    // ==============================

    @GetMapping("/number/{accountNumber}")
    @PreAuthorize("@resourceAuthorization.canAccessAccountByNumber(authentication, #accountNumber)")
    public ResponseEntity<ApiResponse<AccountResponse>> getAccountByNumber(
            @PathVariable String accountNumber) {

        AccountResponse account = accountService.getAccountByNumber(
                accountNumber);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Account retrieved successfully",
                        account));
    }

    // ==============================
    // Retrieve All Accounts
    // ==============================

    @GetMapping
    @PreAuthorize("hasAnyRole('BANKER', 'ADMIN')")
    public ResponseEntity<ApiResponse<PagedResponse<AccountResponse>>> getAllAccounts(

            @RequestParam(defaultValue = "0") int page,

            @RequestParam(defaultValue = "10") int size,

            @RequestParam(defaultValue = "createdAt") String sortBy,

            @RequestParam(defaultValue = "desc") String sortDirection) {

        Pageable pageable = buildPageable(
                page,
                size,
                sortBy,
                sortDirection);

        Page<AccountResponse> accounts = accountService.getAllAccounts(pageable);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Accounts retrieved successfully",
                        PagedResponse.from(accounts)));
    }

    // ==============================
    // Retrieve Customer Accounts
    // ==============================

    @GetMapping("/customer/{customerId}")
    @PreAuthorize("@resourceAuthorization.canAccessCustomer(authentication, #customerId)")
    public ResponseEntity<ApiResponse<PagedResponse<AccountResponse>>> getAccountsByCustomer(

            @PathVariable UUID customerId,

            @RequestParam(defaultValue = "0") int page,

            @RequestParam(defaultValue = "10") int size,

            @RequestParam(defaultValue = "createdAt") String sortBy,

            @RequestParam(defaultValue = "desc") String sortDirection) {

        Pageable pageable = buildPageable(
                page,
                size,
                sortBy,
                sortDirection);

        Page<AccountResponse> accounts = accountService.getAccountsByCustomer(
                customerId,
                pageable);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Customer accounts retrieved successfully",
                        PagedResponse.from(accounts)));
    }

    // ==============================
    // Filter Accounts
    // ==============================

    @GetMapping("/filter")
    @PreAuthorize("hasAnyRole('BANKER', 'ADMIN')")
    public ResponseEntity<ApiResponse<PagedResponse<AccountResponse>>> filterAccounts(

            @RequestParam(required = false) AccountStatus status,

            @RequestParam(required = false) AccountType accountType,

            @RequestParam(defaultValue = "0") int page,

            @RequestParam(defaultValue = "10") int size,

            @RequestParam(defaultValue = "createdAt") String sortBy,

            @RequestParam(defaultValue = "desc") String sortDirection) {

        Pageable pageable = buildPageable(
                page,
                size,
                sortBy,
                sortDirection);

        Page<AccountResponse> accounts = accountService.filterAccounts(
                status,
                accountType,
                pageable);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Accounts filtered successfully",
                        PagedResponse.from(accounts)));
    }

    // ==============================
    // Retrieve Account Balance
    // ==============================

    @GetMapping("/{id}/balance")
    @PreAuthorize("@resourceAuthorization.canAccessAccount(authentication, #id)")
    public ResponseEntity<ApiResponse<AccountBalanceResponse>> getAccountBalance(
            @PathVariable UUID id) {

        AccountBalanceResponse balance = accountService.getAccountBalance(id);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Account balance retrieved successfully",
                        balance));
    }

    // ==============================
    // Update Account Status
    // ==============================

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('BANKER', 'ADMIN')")
    public ResponseEntity<ApiResponse<AccountResponse>> updateAccountStatus(

            @PathVariable UUID id,

            @Valid @RequestBody UpdateAccountStatusRequest request) {

        AccountResponse account = accountService.updateAccountStatus(
                id,
                request);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Account status updated successfully",
                        account));
    }

    // ==============================
    // Pagination and Sorting
    // ==============================

    private Pageable buildPageable(
            int page,
            int size,
            String sortBy,
            String sortDirection) {

        if (page < 0) {

            throw new BusinessRuleException(
                    "Page number must not be negative");
        }

        if (size < 1 || size > 100) {

            throw new BusinessRuleException(
                    "Page size must be between 1 and 100");
        }

        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {

            throw new BusinessRuleException(
                    "Invalid sort field");
        }

        Sort.Direction direction;

        if ("asc".equalsIgnoreCase(sortDirection)) {

            direction = Sort.Direction.ASC;

        } else if ("desc".equalsIgnoreCase(sortDirection)) {

            direction = Sort.Direction.DESC;

        } else {

            throw new BusinessRuleException(
                    "Sort direction must be asc or desc");
        }

        Sort sort = Sort.by(direction, sortBy)
                .and(Sort.by("id").ascending());

        return PageRequest.of(page, size, sort);
    }
}