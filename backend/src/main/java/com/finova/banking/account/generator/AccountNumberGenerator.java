package com.finova.banking.account.generator;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AccountNumberGenerator {

    private final JdbcTemplate jdbcTemplate;

    public String generateAccountNumber() {

        Long sequenceValue = jdbcTemplate.queryForObject(
                "SELECT nextval('account_number_seq')",
                Long.class);

        if (sequenceValue == null
                || sequenceValue < 100000000001L
                || sequenceValue > 999999999999L) {

            throw new IllegalStateException(
                    "Unable to generate a valid account number");
        }

        return sequenceValue.toString();
    }
}