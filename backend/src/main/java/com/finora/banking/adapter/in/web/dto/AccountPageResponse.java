package com.finora.banking.adapter.in.web.dto;

import com.finora.banking.application.model.PageResult;
import com.finora.banking.domain.model.Account;
import java.util.List;

public record AccountPageResponse(List<AccountResponse> data, PaginationResponse pagination) {
    public static AccountPageResponse from(PageResult<Account> page) {
        return new AccountPageResponse(page.items().stream().map(AccountResponse::from).toList(),
                PaginationResponse.from(page));
    }

}
