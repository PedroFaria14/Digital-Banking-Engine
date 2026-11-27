package com.finora.banking.application.port.out;

import com.finora.banking.domain.model.Account;
import java.util.Optional;
import com.finora.banking.application.model.PageQuery;
import com.finora.banking.application.model.PageResult;

public interface AccountRepository {

    Account save(Account account);

    Optional<Account> findById(long id);

    PageResult<Account> findByUserId(long userId, PageQuery query);

    /** Requires an enclosing transaction; the lock lives until that transaction finishes. */
    Optional<Account> findByIdForUpdate(long id);
}
