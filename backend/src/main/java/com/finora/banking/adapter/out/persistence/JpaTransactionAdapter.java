package com.finora.banking.adapter.out.persistence;

import com.finora.banking.adapter.out.persistence.mapper.TransactionPersistenceMapper;
import com.finora.banking.adapter.out.persistence.repository.SpringDataTransactionRepository;
import com.finora.banking.application.port.out.TransactionRepository;
import com.finora.banking.domain.model.BankTransaction;
import com.finora.banking.domain.exception.TransactionAlreadyRecordedException;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import com.finora.banking.application.model.PageResult;
import com.finora.banking.application.model.StatementQuery;
import com.finora.banking.adapter.out.persistence.entity.TransactionEntity;
import com.finora.banking.domain.model.TransactionStatus;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

@Repository
@Transactional(readOnly = true)
public class JpaTransactionAdapter implements TransactionRepository {

    private final SpringDataTransactionRepository repository;

    public JpaTransactionAdapter(SpringDataTransactionRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public BankTransaction append(BankTransaction transaction) {
        if (transaction.id() != null) {
            throw new TransactionAlreadyRecordedException();
        }
        return TransactionPersistenceMapper.toDomain(repository.saveAndFlush(TransactionPersistenceMapper.toEntity(transaction)));
    }

    @Override
    public Optional<BankTransaction> findById(long id) {
        return repository.findById(id).map(TransactionPersistenceMapper::toDomain);
    }

    @Override
    public PageResult<BankTransaction> findByAccountId(long accountId, StatementQuery query) {
        Specification<TransactionEntity> filter = (root, criteria, builder) -> {
            var conditions = new ArrayList<Predicate>();
            conditions.add(builder.or(builder.equal(root.get("sourceAccountId"), accountId),
                    builder.equal(root.get("destinationAccountId"), accountId)));
            conditions.add(builder.equal(root.get("status"), TransactionStatus.COMPLETED));
            if (query.type() != null) conditions.add(builder.equal(root.get("type"), query.type()));
            if (query.from() != null) conditions.add(builder.greaterThanOrEqualTo(root.<Instant>get("occurredAt"), query.from()));
            if (query.to() != null) conditions.add(builder.lessThan(root.<Instant>get("occurredAt"), query.to()));
            return builder.and(conditions.toArray(Predicate[]::new));
        };
        var page = repository.findAll(filter, PageRequest.of(query.page().page(), query.page().size(),
                Sort.by(Sort.Direction.DESC, "occurredAt", "id")));
        return new PageResult<>(page.getContent().stream().map(TransactionPersistenceMapper::toDomain).toList(),
                query.page().page(), query.page().size(), page.getTotalElements());
    }
}
