package com.finova.banking.security.principal;

import com.finova.banking.security.entity.User;

import lombok.Getter;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Getter
public class FinovaUserPrincipal
        implements UserDetails, CredentialsContainer {

    private final UUID userId;

    private final UUID customerId;

    private final String email;

    private String passwordHash;

    private final boolean enabled;

    private final boolean accountNonLocked;

    private final List<GrantedAuthority> authorities;

    public FinovaUserPrincipal(User user) {

        this.userId = user.getId();

        this.customerId = user.getCustomer() == null
                ? null
                : user.getCustomer().getId();

        this.email = user.getEmail();

        this.passwordHash = user.getPasswordHash();

        this.enabled = user.isEnabled();

        this.accountNonLocked = user.isAccountNonLocked();

        this.authorities = user.getRoles()
                .stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority(
                        "ROLE_" + role.getName().name()))
                .toList();
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return accountNonLocked;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public void eraseCredentials() {
        this.passwordHash = null;
    }
}