package com.finora.banking.application.model;

import com.finora.banking.domain.model.Account;
import java.time.Instant;
import java.util.Map;

public record TransactionContext(long userId, ProcessTransactionCommand command,
                                 Map<Long, Account> accounts, Instant occurredAt) {
    public TransactionContext {
        accounts = Map.copyOf(accounts);
    }

    public Account source() { return command.sourceAccountId() == null ? null : accounts.get(command.sourceAccountId()); }
    public Account destination() { return command.destinationAccountId() == null ? null : accounts.get(command.destinationAccountId()); }
}
