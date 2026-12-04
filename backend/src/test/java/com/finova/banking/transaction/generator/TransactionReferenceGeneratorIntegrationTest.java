package com.finova.banking.transaction.generator;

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

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class TransactionReferenceGeneratorIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private TransactionReferenceGenerator generator;

    // ==========================================
    // Real PostgreSQL Reference Generation
    // ==========================================

    @Test
    void shouldGenerateValidReferenceFromDatabase() {

        String reference = generator.generateReferenceNumber();

        assertThat(reference)
                .isNotNull()
                .hasSize(15)
                .matches("^TXN[0-9]{12}$");
    }

    @Test
    void shouldGenerateSequentialReferences() {

        String first = generator.generateReferenceNumber();

        String second = generator.generateReferenceNumber();

        long firstValue = Long.parseLong(first.substring(3));

        long secondValue = Long.parseLong(second.substring(3));

        assertThat(secondValue)
                .isEqualTo(firstValue + 1);
    }

    // ==========================================
    // Sequential Uniqueness
    // ==========================================

    @Test
    void shouldGenerate100UniqueSequentialReferences() {

        Set<String> references = new HashSet<>();

        for (int i = 0; i < 100; i++) {

            references.add(
                    generator.generateReferenceNumber());
        }

        assertThat(references)
                .hasSize(100)
                .allMatch(reference -> reference.matches("^TXN[0-9]{12}$"));
    }

    // ==========================================
    // Concurrent Uniqueness
    // ==========================================

    @Test
    void shouldGenerate100UniqueConcurrentReferences()
            throws Exception {

        int requestCount = 100;
        int threadCount = 10;

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);

        CountDownLatch startSignal = new CountDownLatch(1);

        try {

            List<Callable<String>> tasks = new ArrayList<>();

            for (int i = 0; i < requestCount; i++) {

                tasks.add(() -> {

                    startSignal.await();

                    return generator.generateReferenceNumber();
                });
            }

            List<Future<String>> futures = new ArrayList<>();

            for (Callable<String> task : tasks) {

                futures.add(executor.submit(task));
            }

            startSignal.countDown();

            Set<String> references = new HashSet<>();

            for (Future<String> future : futures) {

                references.add(
                        future.get(30, TimeUnit.SECONDS));
            }

            assertThat(references)
                    .hasSize(requestCount)
                    .allMatch(reference -> reference.matches("^TXN[0-9]{12}$"));

        } finally {

            executor.shutdownNow();
        }
    }
}