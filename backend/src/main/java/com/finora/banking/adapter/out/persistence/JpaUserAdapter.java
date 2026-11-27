package com.finora.banking.adapter.out.persistence;

import com.finora.banking.adapter.out.persistence.mapper.UserPersistenceMapper;
import com.finora.banking.adapter.out.persistence.repository.SpringDataUserRepository;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.domain.model.EmailAddress;
import com.finora.banking.domain.model.User;
import com.finora.banking.domain.exception.EmailAlreadyExistsException;
import org.springframework.dao.DataIntegrityViolationException;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class JpaUserAdapter implements UserRepository {

    private final SpringDataUserRepository repository;

    public JpaUserAdapter(SpringDataUserRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public User save(User user) {
        try {
            return UserPersistenceMapper.toDomain(repository.saveAndFlush(UserPersistenceMapper.toEntity(user)));
        } catch (DataIntegrityViolationException exception) {
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (cause instanceof org.hibernate.exception.ConstraintViolationException constraint
                        && "uk_users_email".equals(constraint.getConstraintName())) {
                    throw new EmailAlreadyExistsException();
                }
            }
            throw exception;
        }
    }

    @Override
    public Optional<User> findById(long id) {
        return repository.findById(id).map(UserPersistenceMapper::toDomain);
    }

    @Override
    public Optional<User> findByEmail(EmailAddress email) {
        return repository.findByEmail(email.value()).map(UserPersistenceMapper::toDomain);
    }
}
