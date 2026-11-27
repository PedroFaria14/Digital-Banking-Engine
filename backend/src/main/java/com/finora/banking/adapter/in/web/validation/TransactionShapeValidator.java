package com.finora.banking.adapter.in.web.validation;

import com.finora.banking.adapter.in.web.dto.TransactionRequest;
import com.finora.banking.application.exception.InvalidInputException;
import com.finora.banking.application.model.TransactionInputRules;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public final class TransactionShapeValidator implements ConstraintValidator<ValidTransactionShape, TransactionRequest> {
    @Override
    public boolean isValid(TransactionRequest request, ConstraintValidatorContext context) {
        if (request == null || request.type() == null) return true;
        try {
            TransactionInputRules.validate(request.type(), request.sourceAccountId(), request.destinationAccountId());
            return true;
        } catch (InvalidInputException exception) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate("{validation.transaction}")
                    .addPropertyNode(exception.field()).addConstraintViolation();
            return false;
        }
    }
}
