package com.finora.banking.adapter.in.web.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = TransactionShapeValidator.class)
public @interface ValidTransactionShape {
    String message() default "{validation.transaction}";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
