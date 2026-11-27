package com.finora.banking.application.model;

import com.finora.banking.domain.model.Account;
import com.finora.banking.domain.model.BankTransaction;
import java.util.List;

public record TransactionPlan(List<Account> updatedAccounts, BankTransaction transaction) {
    public TransactionPlan {
        updatedAccounts = List.copyOf(updatedAccounts);
    }
}
