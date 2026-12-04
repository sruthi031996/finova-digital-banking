package com.finova.banking.transaction.idempotency;

import com.finova.banking.transaction.dto.DepositRequest;
import com.finova.banking.transaction.dto.WithdrawalRequest;
import com.finova.banking.transaction.dto.TransferRequest;
import com.finova.banking.transaction.entity.TransactionType;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

@Component
public class TransactionRequestHasher {

    public String hashDeposit(DepositRequest request) {

        return generateHash(
                TransactionType.DEPOSIT,
                null,
                request.accountId(),
                request.amount(),
                request.description());
    }

    public String hashWithdrawal(WithdrawalRequest request) {

        return generateHash(
                TransactionType.WITHDRAWAL,
                request.accountId(),
                null,
                request.amount(),
                request.description());
    }

    public String hashTransfer(TransferRequest request) {

        return generateHash(
                TransactionType.TRANSFER,
                request.sourceAccountId(),
                request.destinationAccountId(),
                request.amount(),
                request.description());
    }

    private String generateHash(
            TransactionType type,
            UUID sourceAccountId,
            UUID destinationAccountId,
            BigDecimal amount,
            String description) {

        String normalizedAmount = amount
                .setScale(2, RoundingMode.UNNECESSARY)
                .toPlainString();

        String canonicalRequest = encode(type.name())
                + encode(sourceAccountId == null
                        ? null
                        : sourceAccountId.toString())
                + encode(destinationAccountId == null
                        ? null
                        : destinationAccountId.toString())
                + encode(normalizedAmount)
                + encode("USD")
                + encode(description);

        try {

            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    canonicalRequest.getBytes(
                            StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "Unable to generate transaction request hash",
                    exception);
        }
    }

    private String encode(String value) {

        if (value == null) {
            return "-1:";
        }

        return value.length() + ":" + value;
    }
}