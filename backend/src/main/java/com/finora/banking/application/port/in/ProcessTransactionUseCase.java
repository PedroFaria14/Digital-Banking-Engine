package com.finora.banking.application.port.in;

import com.finora.banking.application.model.ProcessTransactionCommand;
import com.finora.banking.domain.model.BankTransaction;

public interface ProcessTransactionUseCase {
    BankTransaction process(ProcessTransactionCommand command);
}
