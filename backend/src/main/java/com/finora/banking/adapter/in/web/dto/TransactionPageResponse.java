package com.finora.banking.adapter.in.web.dto;

import com.finora.banking.application.model.PageResult;
import com.finora.banking.domain.model.BankTransaction;
import java.util.List;

public record TransactionPageResponse(List<TransactionResponse> data, PaginationResponse pagination) {
    public static TransactionPageResponse from(PageResult<BankTransaction> result) {
        return new TransactionPageResponse(result.items().stream().map(TransactionResponse::from).toList(), PaginationResponse.from(result));
    }
}
