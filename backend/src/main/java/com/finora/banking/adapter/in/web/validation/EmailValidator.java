package com.finora.banking.adapter.in.web.validation;

import com.finora.banking.domain.model.EmailAddress;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public final class EmailValidator implements ConstraintValidator<ValidEmail, String> {
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return false;
        }
        try {
            new EmailAddress(value);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
