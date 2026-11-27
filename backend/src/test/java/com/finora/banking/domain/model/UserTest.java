package com.finora.banking.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UserTest {

    @Test
    void normalizesEmailAndCreatesACustomerWithoutLeakingSensitiveFields() {
        EmailAddress email = new EmailAddress("  ANA@EXAMPLE.COM  ");
        User user = User.register("  Ana Silva  ", email, "encoded-password-for-test", Instant.EPOCH);
        assertThat(email.value()).isEqualTo("ana@example.com");
        assertThat(user.name()).isEqualTo("Ana Silva");
        assertThat(user.id()).isNull();
        assertThat(user.role()).isEqualTo(UserRole.CUSTOMER);
        assertThat(user.toString()).doesNotContain("Ana", "ana@example.com", "encoded-password-for-test");
        assertThat(email.toString()).doesNotContain(email.value());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "user", "user@", "@example.com", "user@example", "a b@example.com", "a@b@c.com"})
    void rejectsMalformedEmail(String email) {
        assertThatThrownBy(() -> new EmailAddress(email)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsBlankNamesMissingHashesAndInvalidIds() {
        EmailAddress email = new EmailAddress("ana@example.com");
        assertThatThrownBy(() -> User.register(" ", email, "encoded", Instant.EPOCH))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> User.register("Ana", email, " ", Instant.EPOCH))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new User(-1L, "Ana", email, "encoded", UserRole.CUSTOMER, Instant.EPOCH))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
