package com.finova.banking.transaction.generator;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TransactionReferenceGenerator {

    private static final String PREFIX = "TXN";

    private static final long MIN_SEQUENCE_VALUE = 100000000001L;

    private static final long MAX_SEQUENCE_VALUE = 999999999999L;

    private final JdbcTemplate jdbcTemplate;

    public String generateReferenceNumber() {

        Long sequenceValue = jdbcTemplate.queryForObject(
                "SELECT nextval('transaction_reference_seq')",
                Long.class);

        if (sequenceValue == null
                || sequenceValue < MIN_SEQUENCE_VALUE
                || sequenceValue > MAX_SEQUENCE_VALUE) {

            throw new IllegalStateException(
                    "Unable to generate a valid transaction reference number");
        }

        return PREFIX + sequenceValue;
    }
}