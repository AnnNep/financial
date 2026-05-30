package ru.annnep.financial.financial.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.annnep.financial.financial.entity.Account;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    List<Account> findAllByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    Optional<Account> findByIdAndOwnerId(Long id, Long ownerId);

    @Query("SELECT COALESCE(SUM(a.balance), 0) FROM Account a WHERE a.owner.id = :ownerId")
    BigDecimal sumBalanceByOwnerId(Long ownerId);
}
