package com.finova.banking.transaction.controller;

import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.response.ApiResponse;
import com.finova.banking.common.response.PagedResponse;

import com.finova.banking.transaction.dto.DepositRequest;
import com.finova.banking.transaction.dto.WithdrawalRequest;
import com.finova.banking.transaction.dto.TransferRequest;
import com.finova.banking.transaction.dto.TransactionResponse;
import com.finova.banking.transaction.dto.TransactionHistoryResponse;
import com.finova.banking.transaction.entity.TransactionType;
import com.finova.banking.transaction.service.TransactionService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.net.URI;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
public class TransactionController {

        private final TransactionService transactionService;

        private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
                        "createdAt",
                        "amount",
                        "entryType",
                        "balanceBefore",
                        "balanceAfter");

        // ==========================================
        // Deposit
        // ==========================================
        @PostMapping("/deposit")
        @PreAuthorize("hasRole('CUSTOMER')")
        public ResponseEntity<ApiResponse<TransactionResponse>> deposit(
                        @RequestHeader("Idempotency-Key") UUID idempotencyKey,

                        @Valid @RequestBody DepositRequest request) {

                TransactionResponse transaction = transactionService.deposit(
                                request,
                                idempotencyKey);

                return ResponseEntity.created(
                                URI.create(
                                                "/api/v1/transactions/" + transaction.id()))
                                .body(
                                                ApiResponse.success(
                                                                "Deposit completed successfully",
                                                                transaction));
        }

        // ==========================================
        // Withdrawal
        // ==========================================

        @PostMapping("/withdraw")
        @PreAuthorize("hasRole('CUSTOMER')")
        public ResponseEntity<ApiResponse<TransactionResponse>> withdraw(
                        @RequestHeader("Idempotency-Key") UUID idempotencyKey,

                        @Valid @RequestBody WithdrawalRequest request) {

                TransactionResponse transaction = transactionService.withdraw(
                                request,
                                idempotencyKey);

                return ResponseEntity.created(
                                URI.create(
                                                "/api/v1/transactions/" + transaction.id()))
                                .body(
                                                ApiResponse.success(
                                                                "Withdrawal completed successfully",
                                                                transaction));
        }

        // ==========================================
        // Fund Transfer
        // ==========================================

        @PostMapping("/transfer")
        @PreAuthorize("hasRole('CUSTOMER')")
        public ResponseEntity<ApiResponse<TransactionResponse>> transfer(
                        @RequestHeader("Idempotency-Key") UUID idempotencyKey,

                        @Valid @RequestBody TransferRequest request) {

                TransactionResponse transaction = transactionService.transfer(
                                request,
                                idempotencyKey);

                return ResponseEntity.created(
                                URI.create(
                                                "/api/v1/transactions/" + transaction.id()))
                                .body(
                                                ApiResponse.success(
                                                                "Transfer completed successfully",
                                                                transaction));
        }

        // ==========================================
        // Retrieve Transaction by ID
        // ==========================================

        @GetMapping("/{id}")
        @PreAuthorize("hasAnyRole('BANKER', 'ADMIN')")
        public ResponseEntity<ApiResponse<TransactionResponse>> getTransactionById(
                        @PathVariable UUID id) {

                TransactionResponse transaction = transactionService.getTransactionById(id);

                return ResponseEntity.ok(
                                ApiResponse.success(
                                                "Transaction retrieved successfully",
                                                transaction));
        }

        // ==========================================
        // Retrieve Transaction by Reference
        // ==========================================

        @GetMapping("/reference/{referenceNumber}")
        @PreAuthorize("hasAnyRole('BANKER', 'ADMIN')")
        public ResponseEntity<ApiResponse<TransactionResponse>> getTransactionByReference(
                        @PathVariable String referenceNumber) {

                TransactionResponse transaction = transactionService.getTransactionByReference(
                                referenceNumber);

                return ResponseEntity.ok(
                                ApiResponse.success(
                                                "Transaction retrieved successfully",
                                                transaction));
        }

        // ==========================================
        // Account Transaction History
        // ==========================================

        @GetMapping("/account/{accountId}")
        @PreAuthorize("@resourceAuthorization.canAccessAccount(authentication, #accountId)")
        public ResponseEntity<ApiResponse<PagedResponse<TransactionHistoryResponse>>> getAccountHistory(

                        @PathVariable UUID accountId,

                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,

                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,

                        @RequestParam(required = false) TransactionType transactionType,

                        @RequestParam(defaultValue = "0") int page,

                        @RequestParam(defaultValue = "10") int size,

                        @RequestParam(defaultValue = "createdAt") String sortBy,

                        @RequestParam(defaultValue = "desc") String sortDirection) {

                Pageable pageable = buildPageable(
                                page,
                                size,
                                sortBy,
                                sortDirection);

                Page<TransactionHistoryResponse> history = transactionService.getAccountHistory(
                                accountId,
                                startDate,
                                endDate,
                                transactionType,
                                pageable);

                return ResponseEntity.ok(
                                ApiResponse.success(
                                                "Transaction history retrieved successfully",
                                                PagedResponse.from(history)));
        }

        // ==========================================
        // Pagination and Sorting
        // ==========================================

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

                return PageRequest.of(
                                page,
                                size,
                                sort);
        }
}