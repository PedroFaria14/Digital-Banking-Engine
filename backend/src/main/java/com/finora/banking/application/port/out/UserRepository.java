package com.finora.banking.application.port.out;

import com.finora.banking.domain.model.EmailAddress;
import com.finora.banking.domain.model.User;
import java.util.Optional;

public interface UserRepository {

    User save(User user);

    Optional<User> findById(long id);

    Optional<User> findByEmail(EmailAddress email);
}
