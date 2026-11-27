package com.finora.banking.application.usecase;

import com.finora.banking.application.model.PageResult;
import com.finora.banking.application.model.StatementQuery;
import com.finora.banking.application.port.in.GetAccountUseCase;
import com.finora.banking.application.port.in.GetStatementUseCase;
import com.finora.banking.application.port.out.TransactionRepository;
import com.finora.banking.domain.model.BankTransaction;

public final class GetStatementService implements GetStatementUseCase {
    private final GetAccountUseCase accounts;
    private final TransactionRepository transactions;

    public GetStatementService(GetAccountUseCase accounts, TransactionRepository transactions) {
        this.accounts = accounts;
        this.transactions = transactions;
    }

    @Override
    public PageResult<BankTransaction> getOwnAccountStatement(long accountId, StatementQuery query) {
        accounts.getOwnAccount(accountId);
        return transactions.findByAccountId(accountId, query);
    }
}
