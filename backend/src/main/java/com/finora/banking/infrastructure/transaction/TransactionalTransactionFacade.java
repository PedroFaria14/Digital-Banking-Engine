package com.finora.banking.infrastructure.transaction;

import com.finora.banking.application.model.ProcessTransactionCommand;
import com.finora.banking.application.port.in.ProcessTransactionUseCase;
import com.finora.banking.domain.model.BankTransaction;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

/** Keeps framework transaction boundaries outside the application and domain. */
public class TransactionalTransactionFacade implements ProcessTransactionUseCase {
    private final ProcessTransactionUseCase delegate;

    public TransactionalTransactionFacade(ProcessTransactionUseCase delegate) {
        this.delegate = delegate;
    }

    @Override
    @Transactional(timeout = 10, isolation = Isolation.READ_COMMITTED)
    public BankTransaction process(ProcessTransactionCommand command) {
        return delegate.process(command);
    }
}
