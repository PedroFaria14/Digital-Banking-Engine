package com.finora.banking.adapter.out.persistence.repository;

import com.finora.banking.adapter.out.persistence.entity.AccountEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SpringDataAccountRepository extends JpaRepository<AccountEntity, Long> {

    Page<AccountEntity> findByUserId(long userId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select account from AccountEntity account where account.id = :id")
    Optional<AccountEntity> findByIdForUpdate(@Param("id") long id);
}
