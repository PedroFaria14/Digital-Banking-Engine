package com.finora.banking.application.usecase;

import com.finora.banking.application.model.RegisterUserCommand;
import com.finora.banking.application.model.UserProfile;
import com.finora.banking.application.port.in.RegisterUserUseCase;
import com.finora.banking.application.port.out.PasswordHasher;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.domain.exception.EmailAlreadyExistsException;
import com.finora.banking.domain.model.User;
import java.time.Clock;

public final class RegisterUserService implements RegisterUserUseCase {

    private final UserRepository users;
    private final PasswordHasher passwords;
    private final Clock clock;

    public RegisterUserService(UserRepository users, PasswordHasher passwords, Clock clock) {
        this.users = users;
        this.passwords = passwords;
        this.clock = clock;
    }

    @Override
    public UserProfile register(RegisterUserCommand command) {
        if (users.findByEmail(command.email()).isPresent()) {
            throw new EmailAlreadyExistsException();
        }
        User user = User.register(command.name(), command.email(), passwords.hash(command.password()), clock.instant());
        return UserProfile.from(users.save(user));
    }
}
