package com.finora.banking.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finora.banking.domain.exception.InsufficientFundsException;
import com.finora.banking.domain.exception.BalanceLimitExceededException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MoneyTest {

    @Test
    void normalizesValidAmountsWithoutRounding() {
        assertThat(new Money(new BigDecimal("10"))).isEqualTo(new Money(new BigDecimal("10.00")));
        assertThat(Money.zero().amount()).isEqualTo(new BigDecimal("0.00"));
        assertThat(new Money(Money.MAXIMUM).amount()).isEqualTo(Money.MAXIMUM);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.01", "1.001", "1.000", "100000000000000000.00"})
    void rejectsNegativeExcessPrecisionAndOutOfRangeAmounts(String amount) {
        assertThatThrownBy(() -> new Money(new BigDecimal(amount))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingAmount() {
        assertThatThrownBy(() -> new Money(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsOverflowWithoutChangingTheOriginalValue() {
        Money maximum = new Money(Money.MAXIMUM);
        assertThatThrownBy(() -> maximum.add(new Money(new BigDecimal("0.01"))))
                .isInstanceOf(BalanceLimitExceededException.class);
        assertThat(maximum.amount()).isEqualTo(Money.MAXIMUM);
    }

    @Test
    void preventsNegativeResults() {
        assertThatThrownBy(() -> Money.zero().subtract(new Money(BigDecimal.ONE)))
                .isInstanceOf(InsufficientFundsException.class);
    }
}
