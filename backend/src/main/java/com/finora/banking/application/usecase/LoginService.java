package com.finora.banking.application.usecase;

import com.finora.banking.application.exception.InvalidCredentialsException;
import com.finora.banking.application.model.AccessToken;
import com.finora.banking.application.model.LoginCommand;
import com.finora.banking.application.port.in.LoginUseCase;
import com.finora.banking.application.port.out.PasswordHasher;
import com.finora.banking.application.port.out.TokenIssuer;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.domain.model.User;
import java.util.Optional;
import java.util.UUID;

public final class LoginService implements LoginUseCase {

    private final UserRepository users;
    private final PasswordHasher passwords;
    private final TokenIssuer tokens;
    private final String dummyHash;

    public LoginService(UserRepository users, PasswordHasher passwords, TokenIssuer tokens) {
        this.users = users;
        this.passwords = passwords;
        this.tokens = tokens;
        this.dummyHash = passwords.hash(UUID.randomUUID().toString());
    }

    @Override
    public AccessToken login(LoginCommand command) {
        Optional<User> user = users.findByEmail(command.email());
        // Always execute the expensive password comparison, including for an unknown email.
        boolean matches = passwords.matches(command.password(), user.map(User::passwordHash).orElse(dummyHash));
        if (user.isEmpty() || !matches) {
            throw new InvalidCredentialsException();
        }
        return tokens.issue(user.orElseThrow().id());
    }
}
