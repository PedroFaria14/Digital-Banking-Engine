package com.finora.banking.application.model;

import com.finora.banking.domain.model.BankTransaction;
import com.finora.banking.domain.model.Money;
import com.finora.banking.domain.model.TransactionType;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

public record ProcessTransactionCommand(TransactionType type, Long sourceAccountId, Long destinationAccountId,
                                        Money amount, UUID idempotencyKey) {
    public ProcessTransactionCommand {
        TransactionInputRules.validate(type, sourceAccountId, destinationAccountId);
        Objects.requireNonNull(amount, "Amount is required");
        Objects.requireNonNull(idempotencyKey, "Idempotency key is required");
    }

    public List<Long> orderedAccountIds() {
        return Stream.of(sourceAccountId, destinationAccountId).filter(Objects::nonNull).distinct().sorted().toList();
    }

    public boolean matches(BankTransaction transaction) {
        return type == transaction.type() && Objects.equals(sourceAccountId, transaction.sourceAccountId())
                && Objects.equals(destinationAccountId, transaction.destinationAccountId()) && amount.equals(transaction.amount());
    }

    @Override
    public String toString() { return "ProcessTransactionCommand[type=" + type + "]"; }
}
