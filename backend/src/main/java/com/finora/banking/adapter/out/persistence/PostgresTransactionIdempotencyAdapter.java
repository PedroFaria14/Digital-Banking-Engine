package com.finora.banking.adapter.out.persistence;

import com.finora.banking.adapter.out.persistence.mapper.TransactionPersistenceMapper;
import com.finora.banking.adapter.out.persistence.repository.SpringDataTransactionRepository;
import com.finora.banking.application.port.out.TransactionIdempotencyRepository;
import com.finora.banking.domain.model.BankTransaction;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class PostgresTransactionIdempotencyAdapter implements TransactionIdempotencyRepository {
    private final JdbcTemplate jdbc;
    private final SpringDataTransactionRepository transactions;

    public PostgresTransactionIdempotencyAdapter(JdbcTemplate jdbc, SpringDataTransactionRepository transactions) {
        this.jdbc = jdbc;
        this.transactions = transactions;
    }

    @Override
    public Optional<BankTransaction> findWithLock(long userId, UUID key) {
        jdbc.execute("SET LOCAL lock_timeout = '5s'");
        // Transaction-scoped lock also serializes requests when no idempotency row exists yet.
        // Hash collisions merely serialize unrelated requests; the real lookup still uses the full user/key.
        jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))",
                (ResultSetExtractor<Void>) result -> { result.next(); return null; }, userId + ":" + key);
        var ids = jdbc.queryForList("SELECT transaction_id FROM banking.transaction_idempotency WHERE user_id = ? AND request_key = ?",
                Long.class, userId, key);
        if (ids.isEmpty()) return Optional.empty();
        return Optional.of(TransactionPersistenceMapper.toDomain(transactions.findById(ids.getFirst()).orElseThrow()));
    }

    @Override
    public void record(long userId, UUID key, long transactionId) {
        jdbc.update("INSERT INTO banking.transaction_idempotency(user_id, request_key, transaction_id) VALUES (?, ?, ?)",
                userId, key, transactionId);
    }
}
