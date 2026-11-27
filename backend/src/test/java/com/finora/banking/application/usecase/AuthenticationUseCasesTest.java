package com.finora.banking.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.finora.banking.application.exception.InvalidCredentialsException;
import com.finora.banking.application.exception.UserNotFoundException;
import com.finora.banking.application.model.AccessToken;
import com.finora.banking.application.model.LoginCommand;
import com.finora.banking.application.model.PasswordPolicy;
import com.finora.banking.application.model.RegisterUserCommand;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import com.finora.banking.application.port.out.PasswordHasher;
import com.finora.banking.application.port.out.TokenIssuer;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.domain.exception.EmailAlreadyExistsException;
import com.finora.banking.domain.model.EmailAddress;
import com.finora.banking.domain.model.User;
import com.finora.banking.domain.model.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthenticationUseCasesTest {

    private static final String PASSWORD = "correct horse battery!";
    private static final EmailAddress EMAIL = new EmailAddress("ana@example.com");
    private static final Instant NOW = Instant.parse("2026-11-27T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock private UserRepository users;
    @Mock private PasswordHasher passwords;
    @Mock private TokenIssuer tokens;
    @Mock private CurrentUserIdentity identity;

    @Test
    void registersUsingTheHashPortAndTheInjectedClock() {
        when(passwords.hash(PASSWORD)).thenReturn("encoded-password");
        when(users.save(any())).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            return new User(1L, user.name(), user.email(), user.passwordHash(), user.role(), user.createdAt());
        });
        var service = new RegisterUserService(users, passwords, CLOCK);
        var profile = service.register(new RegisterUserCommand("Ana", EMAIL, PASSWORD));
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().passwordHash()).isEqualTo("encoded-password").isNotEqualTo(PASSWORD);
        assertThat(saved.getValue().createdAt()).isEqualTo(NOW);
        assertThat(profile.id()).isEqualTo(1L);
        assertThat(profile.role()).isEqualTo("CUSTOMER");
    }

    @Test
    void rejectsAnAlreadyRegisteredEmailBeforeHashing() {
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user()));
        var service = new RegisterUserService(users, passwords, CLOCK);
        assertThatThrownBy(() -> service.register(new RegisterUserCommand("Ana", EMAIL, PASSWORD)))
                .isInstanceOf(EmailAlreadyExistsException.class);
        verifyNoInteractions(passwords);
    }

    @Test
    void issuesATokenOnlyAfterAValidPasswordComparison() {
        when(passwords.hash(anyString())).thenReturn("dummy-hash");
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user()));
        when(passwords.matches(PASSWORD, "stored-hash")).thenReturn(true);
        when(tokens.issue(1L)).thenReturn(new AccessToken("test-only-token", 900));
        var service = new LoginService(users, passwords, tokens);
        assertThat(service.login(new LoginCommand(EMAIL, PASSWORD)).expiresIn()).isEqualTo(900);
        verify(tokens).issue(1L);
    }

    @Test
    void stillPerformsPasswordWorkForAnUnknownEmail() {
        when(passwords.hash(anyString())).thenReturn("dummy-hash");
        var service = new LoginService(users, passwords, tokens);
        assertThatThrownBy(() -> service.login(new LoginCommand(EMAIL, PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(passwords).matches(PASSWORD, "dummy-hash");
        verifyNoInteractions(tokens);
    }

    @Test
    void rejectsAWrongPasswordWithoutIssuingAToken() {
        when(passwords.hash(anyString())).thenReturn("dummy-hash");
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user()));
        var service = new LoginService(users, passwords, tokens);
        assertThatThrownBy(() -> service.login(new LoginCommand(EMAIL, PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(tokens);
    }

    @Test
    void loadsTheProfileFromTheAuthenticatedIdentityOnly() {
        when(identity.requireUserId()).thenReturn(1L);
        when(users.findById(1L)).thenReturn(Optional.of(user()));
        var service = new GetCurrentUserService(users, identity);
        assertThat(service.getCurrentUser().email()).isEqualTo(EMAIL.value());
        verify(users).findById(1L);
    }

    @Test
    void handlesADeletedSubjectWithoutInventingAProfile() {
        when(identity.requireUserId()).thenReturn(1L);
        assertThatThrownBy(() -> new GetCurrentUserService(users, identity).getCurrentUser())
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void respectsTheBcryptByteLimitAndNeverTrimsPasswords() {
        assertThat(PasswordPolicy.accepts("a".repeat(12))).isTrue();
        assertThat(PasswordPolicy.accepts("a".repeat(72))).isTrue();
        assertThat(PasswordPolicy.accepts("á".repeat(36))).isTrue();
        assertThat(PasswordPolicy.accepts("🙂".repeat(18))).isTrue();
        assertThat(PasswordPolicy.accepts("á".repeat(37))).isFalse();
        assertThat(PasswordPolicy.accepts("a".repeat(73))).isFalse();
        assertThat(PasswordPolicy.accepts(" ".repeat(12))).isFalse();
        assertThat(PasswordPolicy.accepts(null)).isFalse();
        var command = new RegisterUserCommand("Ana", EMAIL, "  valid password  ");
        assertThat(command.password()).isEqualTo("  valid password  ");
        assertThat(command.toString()).doesNotContain(command.password(), EMAIL.value());
        assertThat(new AccessToken("sensitive-token", 900).toString()).doesNotContain("sensitive-token");
    }

    private User user() {
        return new User(1L, "Ana", EMAIL, "stored-hash", UserRole.CUSTOMER, NOW);
    }
}
