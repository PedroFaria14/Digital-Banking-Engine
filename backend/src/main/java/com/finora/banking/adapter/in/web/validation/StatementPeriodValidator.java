package com.finora.banking.adapter.in.web.validation;

import com.finora.banking.adapter.in.web.dto.StatementFiltersRequest;
import com.finora.banking.application.exception.InvalidInputException;
import com.finora.banking.application.model.StatementPeriodRules;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public final class StatementPeriodValidator implements ConstraintValidator<ValidStatementPeriod, StatementFiltersRequest> {
    @Override
    public boolean isValid(StatementFiltersRequest filters, ConstraintValidatorContext context) {
        if (filters == null) return true;
        try {
            StatementPeriodRules.validate(filters.from(), filters.to());
            return true;
        } catch (InvalidInputException exception) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate("{validation.period}")
                    .addPropertyNode(exception.field()).addConstraintViolation();
            return false;
        }
    }
}
