package com.finova.banking.account.generator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountNumberGeneratorTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private AccountNumberGenerator accountNumberGenerator;

    private static final String SEQUENCE_QUERY = "SELECT nextval('account_number_seq')";

    @BeforeEach
    void setUp() {

        accountNumberGenerator = new AccountNumberGenerator(jdbcTemplate);
    }

    @ParameterizedTest
    @ValueSource(longs = {
            100000000001L,
            100000000002L,
            500000000000L,
            999999999999L
    })
    @DisplayName("Should generate valid account numbers")
    void shouldGenerateValidAccountNumbers(long sequenceValue) {

        when(jdbcTemplate.queryForObject(
                SEQUENCE_QUERY,
                Long.class)).thenReturn(sequenceValue);

        String accountNumber = accountNumberGenerator.generateAccountNumber();

        assertThat(accountNumber)
                .isEqualTo(Long.toString(sequenceValue))
                .hasSize(12)
                .matches("[0-9]{12}");

        verify(jdbcTemplate).queryForObject(
                SEQUENCE_QUERY,
                Long.class);
    }

    @Test
    @DisplayName("Should return different sequence values")
    void shouldReturnDifferentSequenceValues() {

        when(jdbcTemplate.queryForObject(
                SEQUENCE_QUERY,
                Long.class)).thenReturn(
                        100000000001L,
                        100000000002L,
                        100000000003L);

        String first = accountNumberGenerator.generateAccountNumber();

        String second = accountNumberGenerator.generateAccountNumber();

        String third = accountNumberGenerator.generateAccountNumber();

        assertThat(first).isEqualTo("100000000001");
        assertThat(second).isEqualTo("100000000002");
        assertThat(third).isEqualTo("100000000003");

        assertThat(first).isNotEqualTo(second);
        assertThat(second).isNotEqualTo(third);
        assertThat(first).isNotEqualTo(third);
    }

    @Test
    @DisplayName("Should reject null sequence value")
    void shouldRejectNullSequenceValue() {

        when(jdbcTemplate.queryForObject(
                SEQUENCE_QUERY,
                Long.class)).thenReturn(null);

        assertThatThrownBy(
                () -> accountNumberGenerator.generateAccountNumber())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(
                        "Unable to generate a valid account number");
    }

    @ParameterizedTest
    @ValueSource(longs = {
            -1L,
            0L,
            100000000000L,
            1000000000000L
    })
    @DisplayName("Should reject out-of-range sequence values")
    void shouldRejectInvalidSequenceValues(long sequenceValue) {

        when(jdbcTemplate.queryForObject(
                SEQUENCE_QUERY,
                Long.class)).thenReturn(sequenceValue);

        assertThatThrownBy(
                () -> accountNumberGenerator.generateAccountNumber())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(
                        "Unable to generate a valid account number");
    }

    @Test
    @DisplayName("Should propagate database access failure")
    void shouldPropagateDatabaseAccessFailure() {

        when(jdbcTemplate.queryForObject(
                SEQUENCE_QUERY,
                Long.class)).thenThrow(
                        new DataAccessResourceFailureException(
                                "Database unavailable"));

        assertThatThrownBy(
                () -> accountNumberGenerator.generateAccountNumber()).isInstanceOf(
                        DataAccessResourceFailureException.class);
    }
}