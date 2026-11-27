package com.finora.banking.application.pattern.facade;

import com.finora.banking.application.exception.IdempotencyKeyReusedException;
import com.finora.banking.application.exception.UserNotFoundException;
import com.finora.banking.application.model.ProcessTransactionCommand;
import com.finora.banking.application.model.TransactionContext;
import com.finora.banking.application.pattern.chain.TransactionValidator;
import com.finora.banking.application.pattern.factory.TransactionStrategyFactory;
import com.finora.banking.application.port.in.ProcessTransactionUseCase;
import com.finora.banking.application.port.out.AccountRepository;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import com.finora.banking.application.port.out.TransactionIdempotencyRepository;
import com.finora.banking.application.port.out.TransactionRepository;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.application.port.out.TransactionEventPublisher;
import com.finora.banking.domain.event.TransactionCompleted;
import com.finora.banking.domain.model.Account;
import com.finora.banking.domain.model.BankTransaction;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;

/** Facade coordinates locking, validation, strategy, journal and idempotency in one unit of work. */
public final class TransactionFacade implements ProcessTransactionUseCase {
    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final TransactionIdempotencyRepository idempotency;
    private final CurrentUserIdentity identity;
    private final UserRepository users;
    private final TransactionValidator validation;
    private final TransactionStrategyFactory strategies;
    private final Clock clock;
    private final TransactionEventPublisher events;

    public TransactionFacade(AccountRepository accounts, TransactionRepository transactions,
                             TransactionIdempotencyRepository idempotency, CurrentUserIdentity identity,
                             UserRepository users, TransactionValidator validation,
                             TransactionStrategyFactory strategies, Clock clock, TransactionEventPublisher events) {
        this.accounts = accounts;
        this.transactions = transactions;
        this.idempotency = idempotency;
        this.identity = identity;
        this.users = users;
        this.validation = validation;
        this.strategies = strategies;
        this.clock = clock;
        this.events = events;
    }

    @Override
    public BankTransaction process(ProcessTransactionCommand command) {
        long userId = identity.requireUserId();
        users.findById(userId).orElseThrow(UserNotFoundException::new);
        var previous = idempotency.findWithLock(userId, command.idempotencyKey());
        if (previous.isPresent()) {
            if (!command.matches(previous.orElseThrow())) throw new IdempotencyKeyReusedException();
            return previous.orElseThrow();
        }
        var locked = new HashMap<Long, Account>();
        for (long id : command.orderedAccountIds()) {
            accounts.findByIdForUpdate(id).ifPresent(account -> locked.put(id, account));
        }
        var context = new TransactionContext(userId, command, locked, clock.instant().truncatedTo(ChronoUnit.MICROS));
        validation.validate(context);
        var plan = strategies.forType(command.type()).execute(context);
        plan.updatedAccounts().stream().sorted(Comparator.comparing(Account::id)).forEach(accounts::save);
        BankTransaction saved = transactions.append(plan.transaction());
        idempotency.record(userId, command.idempotencyKey(), saved.id());
        var recipients = locked.values().stream().map(Account::userId).distinct().sorted().toList();
        events.publish(new TransactionCompleted(saved.id(), saved.type(), recipients));
        return saved;
    }
}
