package com.finora.banking.application.port.out;

import com.finora.banking.domain.model.BankTransaction;
import java.util.Optional;
import java.util.UUID;

public interface TransactionIdempotencyRepository {
    /** Serializes this user/key until the enclosing transaction ends, including absent records. */
    Optional<BankTransaction> findWithLock(long userId, UUID key);

    /** Must commit or roll back together with the balances and journal. */
    void record(long userId, UUID key, long transactionId);
}
