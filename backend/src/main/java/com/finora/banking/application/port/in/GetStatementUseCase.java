package com.finora.banking.application.port.in;

import com.finora.banking.application.model.PageResult;
import com.finora.banking.application.model.StatementQuery;
import com.finora.banking.domain.model.BankTransaction;

public interface GetStatementUseCase {
    PageResult<BankTransaction> getOwnAccountStatement(long accountId, StatementQuery query);
}
