package com.finora.banking.adapter.out.persistence.mapper;

import com.finora.banking.adapter.out.persistence.entity.TransactionEntity;
import com.finora.banking.domain.model.BankTransaction;
import com.finora.banking.domain.model.Money;

public final class TransactionPersistenceMapper {

    private TransactionPersistenceMapper() {}

    public static TransactionEntity toEntity(BankTransaction transaction) {
        return new TransactionEntity(transaction.id(), transaction.type(), transaction.sourceAccountId(),
                transaction.destinationAccountId(), transaction.amount().amount(), transaction.occurredAt(), transaction.status());
    }

    public static BankTransaction toDomain(TransactionEntity entity) {
        return new BankTransaction(entity.getId(), entity.getType(), entity.getSourceAccountId(),
                entity.getDestinationAccountId(), new Money(entity.getAmount()), entity.getOccurredAt(), entity.getStatus());
    }
}
