package com.finora.banking.application.port.out;

import com.finora.banking.domain.model.BankTransaction;
import java.util.Optional;
import com.finora.banking.application.model.PageResult;
import com.finora.banking.application.model.StatementQuery;

/** Append-only journal of completed operations; no update or deletion is exposed. */
public interface TransactionRepository {

    BankTransaction append(BankTransaction transaction);

    Optional<BankTransaction> findById(long id);

    PageResult<BankTransaction> findByAccountId(long accountId, StatementQuery query);
}
