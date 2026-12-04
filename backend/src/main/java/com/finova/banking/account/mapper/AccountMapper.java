package com.finova.banking.account.mapper;

import com.finova.banking.account.dto.AccountBalanceResponse;
import com.finova.banking.account.dto.AccountResponse;
import com.finova.banking.account.dto.CreateAccountRequest;
import com.finova.banking.account.entity.Account;
import com.finova.banking.account.entity.AccountStatus;
import com.finova.banking.customer.entity.Customer;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class AccountMapper {

    public Account toEntity(
            CreateAccountRequest request,
            Customer customer,
            String accountNumber) {

        Account account = new Account();

        account.setCustomer(customer);
        account.setAccountNumber(accountNumber);
        account.setAccountType(request.accountType());
        account.setBalance(new BigDecimal("0.00"));
        account.setCurrency("USD");
        account.setStatus(AccountStatus.ACTIVE);

        return account;
    }

    public AccountResponse toResponse(Account account) {

        return new AccountResponse(
                account.getId(),
                account.getCustomer().getId(),
                account.getAccountNumber(),
                account.getAccountType(),
                account.getBalance(),
                account.getCurrency(),
                account.getStatus(),
                account.getCreatedAt(),
                account.getUpdatedAt(),
                account.getVersion());
    }

    public AccountBalanceResponse toBalanceResponse(
            Account account) {

        return new AccountBalanceResponse(
                account.getId(),
                account.getAccountNumber(),
                account.getBalance(),
                account.getCurrency(),
                account.getStatus(),
                account.getUpdatedAt());
    }
}