package com.finova.banking.transaction.generator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;

@ExtendWith(MockitoExtension.class)
class TransactionReferenceGeneratorTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private TransactionReferenceGenerator generator;

    private static final String SEQUENCE_QUERY = "SELECT nextval('transaction_reference_seq')";

    @BeforeEach
    void setUp() {

        generator = new TransactionReferenceGenerator(
                jdbcTemplate);
    }

    // ==========================================
    // Valid Reference Generation
    // ==========================================

    @ParameterizedTest
    @ValueSource(longs = {
            100000000001L,
            100000000002L,
            500000000000L,
            999999999999L
    })
    void shouldGenerateValidReferenceNumber(
            long sequenceValue) {

        when(jdbcTemplate.queryForObject(
                SEQUENCE_QUERY,
                Long.class)).thenReturn(sequenceValue);

        String reference = generator.generateReferenceNumber();

        assertThat(reference)
                .isEqualTo("TXN" + sequenceValue);

        assertThat(reference)
                .hasSize(15)
                .matches("^TXN[0-9]{12}$");
    }

    // ==========================================
    // Invalid Sequence Values
    // ==========================================

    @ParameterizedTest
    @ValueSource(longs = {
            -1L,
            0L,
            100000000000L,
            1000000000000L
    })
    void shouldRejectInvalidSequenceValue(
            long sequenceValue) {

        when(jdbcTemplate.queryForObject(
                SEQUENCE_QUERY,
                Long.class)).thenReturn(sequenceValue);

        assertThatThrownBy(
                generator::generateReferenceNumber)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(
                        "Unable to generate a valid transaction reference number");
    }

    @Test
    void shouldRejectNullSequenceValue() {

        when(jdbcTemplate.queryForObject(
                SEQUENCE_QUERY,
                Long.class)).thenReturn(null);

        assertThatThrownBy(
                generator::generateReferenceNumber)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(
                        "Unable to generate a valid transaction reference number");
    }

    // ==========================================
    // Sequential Reference Generation
    // ==========================================

    @Test
    void shouldGenerateDifferentReferencesForMultipleCalls() {

        when(jdbcTemplate.queryForObject(
                SEQUENCE_QUERY,
                Long.class)).thenReturn(
                        100000000001L,
                        100000000002L,
                        100000000003L);

        String first = generator.generateReferenceNumber();

        String second = generator.generateReferenceNumber();

        String third = generator.generateReferenceNumber();

        assertThat(first)
                .isEqualTo("TXN100000000001");

        assertThat(second)
                .isEqualTo("TXN100000000002");

        assertThat(third)
                .isEqualTo("TXN100000000003");

        verify(jdbcTemplate, times(3))
                .queryForObject(
                        SEQUENCE_QUERY,
                        Long.class);
    }

    // ==========================================
    // Database Failure Handling
    // ==========================================

    @Test
    void shouldPropagateDatabaseFailure() {

        when(jdbcTemplate.queryForObject(
                SEQUENCE_QUERY,
                Long.class)).thenThrow(
                        new DataAccessResourceFailureException(
                                "Database unavailable"));

        assertThatThrownBy(
                generator::generateReferenceNumber)
                .isInstanceOf(
                        DataAccessResourceFailureException.class)
                .hasMessage("Database unavailable");
    }
}