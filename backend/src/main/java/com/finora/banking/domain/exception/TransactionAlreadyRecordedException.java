package com.finora.banking.domain.exception;

public final class TransactionAlreadyRecordedException extends RuntimeException {

    public TransactionAlreadyRecordedException() {
        super("A completed transaction cannot be overwritten");
    }
}
