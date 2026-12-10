package com.finova.banking.security.authorization;

import com.finova.banking.account.repository.AccountRepository;
import com.finova.banking.security.principal.FinovaUserPrincipal;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.finova.banking.transaction.repository.TransactionRepository;

import java.util.UUID;

@Component("resourceAuthorization")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ResourceAuthorizationService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    public boolean isOwnCustomer(
            Authentication authentication,
            UUID customerId) {

        FinovaUserPrincipal principal = getPrincipal(authentication);

        if (principal == null || customerId == null) {
            return false;
        }

        return hasRole(authentication, "CUSTOMER")
                && customerId.equals(
                        principal.getCustomerId());
    }

    public boolean isOwnAccount(
            Authentication authentication,
            UUID accountId) {

        FinovaUserPrincipal principal = getPrincipal(authentication);

        if (principal == null
                || accountId == null
                || principal.getCustomerId() == null
                || !hasRole(authentication, "CUSTOMER")) {

            return false;
        }

        return accountRepository
                .findCustomerIdByAccountId(accountId)
                .map(customerId -> customerId.equals(
                        principal.getCustomerId()))
                .orElse(false);
    }

    public boolean ownsBothAccounts(
            Authentication authentication,
            UUID sourceAccountId,
            UUID destinationAccountId) {

        return isOwnAccount(
                authentication,
                sourceAccountId)
                && isOwnAccount(
                        authentication,
                        destinationAccountId);
    }

    public boolean canAccessCustomer(
            Authentication authentication,
            UUID customerId) {

        return isStaff(authentication)
                || isOwnCustomer(
                        authentication,
                        customerId);
    }

    public boolean canAccessAccount(
            Authentication authentication,
            UUID accountId) {

        return isStaff(authentication)
                || isOwnAccount(
                        authentication,
                        accountId);
    }

    public boolean isStaff(
            Authentication authentication) {

        return hasRole(authentication, "BANKER")
                || hasRole(authentication, "ADMIN");
    }

    private boolean hasRole(
            Authentication authentication,
            String role) {

        if (getPrincipal(authentication) == null) {
            return false;
        }

        return authentication.getAuthorities()
                .stream()
                .anyMatch(authority -> authority.getAuthority()
                        .equals("ROLE_" + role));
    }

    private FinovaUserPrincipal getPrincipal(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()) {

            return null;
        }

        if (authentication.getPrincipal() instanceof FinovaUserPrincipal principal) {

            return principal;
        }

        return null;
    }

    public boolean isOwnAccountByNumber(
            Authentication authentication,
            String accountNumber) {

        FinovaUserPrincipal principal = getPrincipal(authentication);

        if (principal == null
                || principal.getCustomerId() == null
                || accountNumber == null
                || accountNumber.isBlank()
                || !hasRole(authentication, "CUSTOMER")) {

            return false;
        }

        return accountRepository
                .findCustomerIdByAccountNumber(accountNumber)
                .map(customerId -> customerId.equals(
                        principal.getCustomerId()))
                .orElse(false);
    }

    public boolean canAccessAccountByNumber(
            Authentication authentication,
            String accountNumber) {

        return isStaff(authentication)
                || isOwnAccountByNumber(
                        authentication,
                        accountNumber);
    }

    public boolean isOwnTransaction(
            Authentication authentication,
            UUID transactionId) {

        FinovaUserPrincipal principal = getPrincipal(authentication);

        if (principal == null
                || principal.getCustomerId() == null
                || transactionId == null
                || !hasRole(authentication, "CUSTOMER")) {

            return false;
        }

        return transactionRepository
                .countOwnedTransactionById(
                        transactionId,
                        principal.getCustomerId()) > 0;
    }

    public boolean isOwnTransactionByReference(
            Authentication authentication,
            String referenceNumber) {

        FinovaUserPrincipal principal = getPrincipal(authentication);

        if (principal == null
                || principal.getCustomerId() == null
                || referenceNumber == null
                || referenceNumber.isBlank()
                || !hasRole(authentication, "CUSTOMER")) {

            return false;
        }

        return transactionRepository
                .countOwnedTransactionByReference(
                        referenceNumber,
                        principal.getCustomerId()) > 0;
    }

    public boolean canAccessTransaction(
            Authentication authentication,
            UUID transactionId) {

        return isStaff(authentication)
                || isOwnTransaction(
                        authentication,
                        transactionId);
    }

    public boolean canAccessTransactionByReference(
            Authentication authentication,
            String referenceNumber) {

        return isStaff(authentication)
                || isOwnTransactionByReference(
                        authentication,
                        referenceNumber);
    }
}