package com.finora.banking.adapter.in.web.dto;

import com.finora.banking.domain.model.Account;
import java.math.BigDecimal;
import java.time.Instant;

public record AccountResponse(long id, String number, BigDecimal balance, String status, Instant createdAt) {
    public static AccountResponse from(Account account) {
        return new AccountResponse(account.id(), account.number(), account.balance().amount(), account.status().name(), account.createdAt());
    }

    @Override public String toString() { return "AccountResponse[id=" + id + ", status=" + status + "]"; }
}
