package com.finova.banking.account.generator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class AccountNumberGeneratorIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private AccountNumberGenerator accountNumberGenerator;

    @Test
    @DisplayName("Should generate a valid account number from PostgreSQL")
    void shouldGenerateAccountNumberFromPostgres() {

        String accountNumber = accountNumberGenerator.generateAccountNumber();

        assertThat(accountNumber)
                .hasSize(12)
                .matches("[0-9]{12}");

        assertThat(Long.parseLong(accountNumber))
                .isBetween(
                        100000000001L,
                        999999999999L);
    }

    @Test
    @DisplayName("Should generate 100 unique sequential account numbers")
    void shouldGenerateUniqueSequentialAccountNumbers() {

        Set<String> accountNumbers = new HashSet<>();

        for (int i = 0; i < 100; i++) {

            String accountNumber = accountNumberGenerator.generateAccountNumber();

            assertThat(accountNumber)
                    .matches("[0-9]{12}");

            accountNumbers.add(accountNumber);
        }

        assertThat(accountNumbers).hasSize(100);
    }

    @Test
    @DisplayName("Should increment account number sequence")
    void shouldIncrementAccountNumberSequence() {

        long first = Long.parseLong(
                accountNumberGenerator.generateAccountNumber());

        long second = Long.parseLong(
                accountNumberGenerator.generateAccountNumber());

        assertThat(second).isEqualTo(first + 1);
    }

    @Test
    @DisplayName("Should generate unique account numbers concurrently")
    void shouldGenerateUniqueAccountNumbersConcurrently()
            throws Exception {

        int numberOfRequests = 100;

        ExecutorService executorService = Executors.newFixedThreadPool(10);

        try {

            List<Future<String>> futures = new ArrayList<>();

            for (int i = 0; i < numberOfRequests; i++) {

                futures.add(
                        executorService.submit(
                                accountNumberGenerator::generateAccountNumber));
            }

            Set<String> accountNumbers = new HashSet<>();

            for (Future<String> future : futures) {

                String accountNumber = future.get(30, TimeUnit.SECONDS);

                assertThat(accountNumber)
                        .matches("[0-9]{12}");

                accountNumbers.add(accountNumber);
            }

            assertThat(accountNumbers)
                    .hasSize(numberOfRequests);

        } finally {

            executorService.shutdownNow();
        }
    }
}