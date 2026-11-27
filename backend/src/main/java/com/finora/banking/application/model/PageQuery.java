package com.finora.banking.application.model;

import com.finora.banking.application.exception.InvalidInputException;

public record PageQuery(int page, int size) {
    public PageQuery {
        if (page < 0 || page > 10_000) {
            throw new InvalidInputException("page");
        }
        if (size < 1 || size > 100) {
            throw new InvalidInputException("size");
        }
    }
}
