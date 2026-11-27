package com.finora.banking.application.port.in;

import com.finora.banking.application.model.PageQuery;
import com.finora.banking.application.model.PageResult;
import com.finora.banking.domain.model.Account;

public interface ListAccountsUseCase {
    PageResult<Account> listOwnAccounts(PageQuery query);
}
