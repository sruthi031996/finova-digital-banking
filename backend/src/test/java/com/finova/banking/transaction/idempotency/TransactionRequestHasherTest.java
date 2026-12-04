package com.finova.banking.transaction.idempotency;

import com.finova.banking.transaction.dto.DepositRequest;
import com.finova.banking.transaction.dto.WithdrawalRequest;
import com.finova.banking.transaction.dto.TransferRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransactionRequestHasherTest {

    private TransactionRequestHasher hasher;

    private static final UUID SOURCE_ACCOUNT_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");

    private static final UUID DESTINATION_ACCOUNT_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");

    @BeforeEach
    void setUp() {

        hasher = new TransactionRequestHasher();
    }

    @Test
    void shouldGenerateValidSha256Hash() {

        String hash = hasher.hashDeposit(
                createDeposit("250.00", "Test deposit"));

        assertThat(hash)
                .hasSize(64)
                .matches("^[a-f0-9]{64}$");
    }

    @Test
    void shouldGenerateSameHashForIdenticalRequests() {

        String first = hasher.hashDeposit(
                createDeposit("250.00", "Test deposit"));

        String second = hasher.hashDeposit(
                createDeposit("250.00", "Test deposit"));

        assertThat(first).isEqualTo(second);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "250",
            "250.0",
            "250.00"
    })
    void shouldNormalizeEquivalentAmounts(String amount) {

        String expected = hasher.hashDeposit(
                createDeposit("250.00", "Test deposit"));

        String actual = hasher.hashDeposit(
                createDeposit(amount, "Test deposit"));

        assertThat(actual).isEqualTo(expected);
    }

    @Test
    void shouldGenerateDifferentHashForDifferentAmounts() {

        String first = hasher.hashDeposit(
                createDeposit("250.00", "Test deposit"));

        String second = hasher.hashDeposit(
                createDeposit("251.00", "Test deposit"));

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void shouldGenerateDifferentHashForDifferentAccounts() {

        DepositRequest first = new DepositRequest(
                SOURCE_ACCOUNT_ID,
                new BigDecimal("250.00"),
                "Test deposit");

        DepositRequest second = new DepositRequest(
                DESTINATION_ACCOUNT_ID,
                new BigDecimal("250.00"),
                "Test deposit");

        assertThat(hasher.hashDeposit(first))
                .isNotEqualTo(hasher.hashDeposit(second));
    }

    @Test
    void shouldGenerateDifferentHashForDifferentDescriptions() {

        String first = hasher.hashDeposit(
                createDeposit("250.00", "Description A"));

        String second = hasher.hashDeposit(
                createDeposit("250.00", "Description B"));

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void shouldDistinguishNullAndEmptyDescriptions() {

        String first = hasher.hashDeposit(
                createDeposit("250.00", null));

        String second = hasher.hashDeposit(
                createDeposit("250.00", ""));

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void shouldGenerateDifferentHashesForTransactionTypes() {

        DepositRequest deposit = createDeposit(
                "250.00",
                "Test transaction");

        WithdrawalRequest withdrawal = new WithdrawalRequest(
                SOURCE_ACCOUNT_ID,
                new BigDecimal("250.00"),
                "Test transaction");

        TransferRequest transfer = new TransferRequest(
                SOURCE_ACCOUNT_ID,
                DESTINATION_ACCOUNT_ID,
                new BigDecimal("250.00"),
                "Test transaction");

        assertThat(java.util.List.of(
                hasher.hashDeposit(deposit),
                hasher.hashWithdrawal(withdrawal),
                hasher.hashTransfer(transfer))).doesNotHaveDuplicates();
    }

    @Test
    void shouldGenerateSameHashForIdenticalWithdrawals() {

        WithdrawalRequest request = new WithdrawalRequest(
                SOURCE_ACCOUNT_ID,
                new BigDecimal("100.00"),
                "Withdrawal");

        assertThat(hasher.hashWithdrawal(request))
                .isEqualTo(hasher.hashWithdrawal(request));
    }

    @Test
    void shouldGenerateSameHashForIdenticalTransfers() {

        TransferRequest request = new TransferRequest(
                SOURCE_ACCOUNT_ID,
                DESTINATION_ACCOUNT_ID,
                new BigDecimal("250.00"),
                "Transfer");

        assertThat(hasher.hashTransfer(request))
                .isEqualTo(hasher.hashTransfer(request));
    }

    @Test
    void shouldGenerateDifferentHashWhenTransferDirectionChanges() {

        TransferRequest first = new TransferRequest(
                SOURCE_ACCOUNT_ID,
                DESTINATION_ACCOUNT_ID,
                new BigDecimal("250.00"),
                "Transfer");

        TransferRequest second = new TransferRequest(
                DESTINATION_ACCOUNT_ID,
                SOURCE_ACCOUNT_ID,
                new BigDecimal("250.00"),
                "Transfer");

        assertThat(hasher.hashTransfer(first))
                .isNotEqualTo(hasher.hashTransfer(second));
    }

    @Test
    void shouldSupportSpecialCharactersInDescription() {

        DepositRequest request = createDeposit(
                "250.00",
                "Payment: café | savings");

        assertThat(hasher.hashDeposit(request))
                .matches("^[a-f0-9]{64}$");

        assertThat(hasher.hashDeposit(request))
                .isEqualTo(hasher.hashDeposit(request));
    }

    @Test
    void shouldNotSilentlyRoundInvalidAmount() {

        DepositRequest request = createDeposit(
                "250.999",
                "Invalid amount");

        assertThatThrownBy(
                () -> hasher.hashDeposit(request)).isInstanceOf(ArithmeticException.class);
    }

    private DepositRequest createDeposit(
            String amount,
            String description) {

        return new DepositRequest(
                SOURCE_ACCOUNT_ID,
                new BigDecimal(amount),
                description);
    }
}