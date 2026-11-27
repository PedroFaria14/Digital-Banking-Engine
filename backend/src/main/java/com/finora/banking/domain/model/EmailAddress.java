package com.finora.banking.domain.model;

import java.util.Locale;
import java.util.regex.Pattern;

public record EmailAddress(String value) {

    private static final Pattern FORMAT = Pattern.compile("^[^\\s@\\p{Cntrl}]+@[^\\s@\\p{Cntrl}]+\\.[^\\s@\\p{Cntrl}]+$");

    public EmailAddress {
        value = DomainChecks.text(value, "Email", 254).toLowerCase(Locale.ROOT);
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Email format is invalid");
        }
    }

    @Override
    public String toString() {
        return "EmailAddress[REDACTED]";
    }
}
