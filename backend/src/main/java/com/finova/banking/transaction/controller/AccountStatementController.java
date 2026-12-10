package com.finova.banking.transaction.controller;

import com.finova.banking.common.response.ApiResponse;

import com.finova.banking.transaction.dto.AccountStatementResponse;
import com.finova.banking.transaction.service.AccountStatementService;

import lombok.RequiredArgsConstructor;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.time.Instant;
import java.util.UUID;

@RestController
@PreAuthorize("@resourceAuthorization.canAccessAccount(authentication, #accountId)")
@RequestMapping("/api/v1/transactions/account")
@RequiredArgsConstructor
public class AccountStatementController {

    private final AccountStatementService statementService;

    @GetMapping("/{accountId}/statement")
    public ResponseEntity<ApiResponse<AccountStatementResponse>> getAccountStatement(

            @PathVariable UUID accountId,

            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,

            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate) {

        AccountStatementResponse statement = statementService.generateStatement(
                accountId,
                startDate,
                endDate);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Account statement generated successfully",
                        statement));
    }
}