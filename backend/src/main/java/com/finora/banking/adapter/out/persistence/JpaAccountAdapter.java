package com.finora.banking.adapter.out.persistence;

import com.finora.banking.adapter.out.persistence.mapper.AccountPersistenceMapper;
import com.finora.banking.adapter.out.persistence.repository.SpringDataAccountRepository;
import com.finora.banking.application.port.out.AccountRepository;
import com.finora.banking.domain.model.Account;
import com.finora.banking.application.model.PageQuery;
import com.finora.banking.application.model.PageResult;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@Repository
@Transactional(readOnly = true)
public class JpaAccountAdapter implements AccountRepository {

    private final SpringDataAccountRepository repository;

    public JpaAccountAdapter(SpringDataAccountRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public Account save(Account account) {
        return AccountPersistenceMapper.toDomain(repository.saveAndFlush(AccountPersistenceMapper.toEntity(account)));
    }

    @Override
    public Optional<Account> findById(long id) {
        return repository.findById(id).map(AccountPersistenceMapper::toDomain);
    }

    @Override
    public PageResult<Account> findByUserId(long userId, PageQuery query) {
        var page = repository.findByUserId(userId, PageRequest.of(query.page(), query.size(), Sort.by(Sort.Direction.DESC, "id")));
        return new PageResult<>(page.getContent().stream().map(AccountPersistenceMapper::toDomain).toList(),
                query.page(), query.size(), page.getTotalElements());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Account> findByIdForUpdate(long id) {
        return repository.findByIdForUpdate(id).map(AccountPersistenceMapper::toDomain);
    }
}
