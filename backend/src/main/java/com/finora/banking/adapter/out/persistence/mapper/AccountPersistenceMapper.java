package com.finora.banking.adapter.out.persistence.mapper;

import com.finora.banking.adapter.out.persistence.entity.AccountEntity;
import com.finora.banking.domain.model.Account;
import com.finora.banking.domain.model.Money;

public final class AccountPersistenceMapper {

    private AccountPersistenceMapper() {}

    public static AccountEntity toEntity(Account account) {
        return new AccountEntity(account.id(), account.userId(), account.number(), account.balance().amount(),
                account.status(), account.version(), account.createdAt());
    }

    public static Account toDomain(AccountEntity entity) {
        return new Account(entity.getId(), entity.getUserId(), entity.getNumber(), new Money(entity.getBalance()),
                entity.getStatus(), entity.getVersion(), entity.getCreatedAt());
    }
}
