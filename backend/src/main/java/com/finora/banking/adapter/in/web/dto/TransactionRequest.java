package com.finora.banking.adapter.in.web.dto;

import com.finora.banking.adapter.in.web.validation.ValidTransactionShape;
import com.finora.banking.domain.model.TransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@ValidTransactionShape
public record TransactionRequest(
        @NotNull(message = "{validation.transaction}") TransactionType type,
        Long sourceAccountId,
        Long destinationAccountId,
        @NotNull(message = "{validation.amount}")
        @DecimalMin(value = "0.01", message = "{validation.amount}")
        @Digits(integer = 17, fraction = 2, message = "{validation.amount}") BigDecimal amount) {
    @Override public String toString() { return "TransactionRequest[type=" + type + "]"; }
}
