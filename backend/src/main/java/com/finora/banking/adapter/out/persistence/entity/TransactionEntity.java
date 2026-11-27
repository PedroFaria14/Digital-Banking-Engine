package com.finora.banking.adapter.out.persistence.entity;

import com.finora.banking.domain.model.TransactionStatus;
import com.finora.banking.domain.model.TransactionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "transactions", schema = "banking")
public class TransactionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionType type;
    @Column(name = "source_account_id")
    private Long sourceAccountId;
    @Column(name = "destination_account_id")
    private Long destinationAccountId;
    @Column(nullable = false, columnDefinition = "numeric")
    private BigDecimal amount;
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionStatus status;

    protected TransactionEntity() {}

    public TransactionEntity(Long id, TransactionType type, Long sourceAccountId, Long destinationAccountId,
                             BigDecimal amount, Instant occurredAt, TransactionStatus status) {
        this.id = id;
        this.type = type;
        this.sourceAccountId = sourceAccountId;
        this.destinationAccountId = destinationAccountId;
        this.amount = amount;
        this.occurredAt = occurredAt;
        this.status = status;
    }

    public Long getId() { return id; }
    public TransactionType getType() { return type; }
    public Long getSourceAccountId() { return sourceAccountId; }
    public Long getDestinationAccountId() { return destinationAccountId; }
    public BigDecimal getAmount() { return amount; }
    public Instant getOccurredAt() { return occurredAt; }
    public TransactionStatus getStatus() { return status; }
}
