package com.finova.banking.security.service;

import com.finova.banking.security.principal.FinovaUserPrincipal;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserService {

    public FinovaUserPrincipal requireCustomer() {

        Authentication authentication = SecurityContextHolder.getContext()
                .getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof FinovaUserPrincipal principal)) {

            throw new AccessDeniedException(
                    "Authenticated customer is required");
        }

        boolean isCustomer = authentication
                .getAuthorities()
                .stream()
                .anyMatch(authority -> "ROLE_CUSTOMER".equals(
                        authority.getAuthority()));

        if (!isCustomer
                || principal.getCustomerId() == null
                || principal.getUserId() == null
                || !principal.isEnabled()
                || !principal.isAccountNonLocked()) {

            throw new AccessDeniedException(
                    "Customer access is required");
        }

        return principal;
    }
}