package com.finora.banking.adapter.in.web.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

public record ApiError(String code, String message,
                       @JsonInclude(JsonInclude.Include.NON_EMPTY) List<FieldViolation> details) {

    public record FieldViolation(String field, String message) {}
}
