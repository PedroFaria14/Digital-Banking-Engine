package com.finora.banking.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class BankTransactionTest {

    @Test
    void recordsEachValidAccountCombination() {
        Money amount = new Money(new BigDecimal("50.00"));
        assertThat(BankTransaction.completed(TransactionType.DEPOSIT, null, 1L, amount, Instant.EPOCH).status())
                .isEqualTo(TransactionStatus.COMPLETED);
        assertThat(BankTransaction.completed(TransactionType.WITHDRAWAL, 1L, null, amount, Instant.EPOCH).type())
                .isEqualTo(TransactionType.WITHDRAWAL);
        BankTransaction transfer = BankTransaction.completed(TransactionType.TRANSFER, 1L, 2L, amount, Instant.EPOCH);
        assertThat(transfer.sourceAccountId()).isEqualTo(1L);
        assertThat(transfer.destinationAccountId()).isEqualTo(2L);
        assertThat(transfer.id()).isNull();
    }

    @ParameterizedTest
    @MethodSource("invalidAccountCombinations")
    void rejectsAccountsThatDoNotMatchTheOperation(TransactionType type, Long source, Long destination) {
        assertThatThrownBy(() -> BankTransaction.completed(type, source, destination,
                new Money(BigDecimal.ONE), Instant.EPOCH)).isInstanceOf(IllegalArgumentException.class);
    }

    static Stream<Arguments> invalidAccountCombinations() {
        return Stream.of(
                Arguments.of(TransactionType.DEPOSIT, null, null),
                Arguments.of(TransactionType.DEPOSIT, 1L, 2L),
                Arguments.of(TransactionType.WITHDRAWAL, null, 1L),
                Arguments.of(TransactionType.WITHDRAWAL, 1L, 2L),
                Arguments.of(TransactionType.TRANSFER, 1L, null),
                Arguments.of(TransactionType.TRANSFER, 1L, 1L),
                Arguments.of(TransactionType.TRANSFER, -1L, 2L));
    }

    @Test
    void rejectsZeroAndMissingType() {
        assertThatThrownBy(() -> BankTransaction.completed(TransactionType.DEPOSIT, null, 1L, Money.zero(), Instant.EPOCH))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BankTransaction.completed(null, null, 1L, new Money(BigDecimal.ONE), Instant.EPOCH))
                .isInstanceOf(NullPointerException.class);
    }
}
