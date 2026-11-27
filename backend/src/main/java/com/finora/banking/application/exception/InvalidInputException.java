package com.finora.banking.application.exception;

public final class InvalidInputException extends RuntimeException {
    private final String field;

    public InvalidInputException(String field) {
        super("Invalid request field");
        this.field = field;
    }

    public String field() { return field; }
}
