package ru.annnep.financial.financial.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.annnep.financial.financial.entity.Transfer;

import java.util.List;
import java.util.Optional;

public interface TransferRepository extends JpaRepository<Transfer, Long> {

    @Query("""
            SELECT t FROM Transfer t
            JOIN FETCH t.fromAccount fa
            JOIN FETCH t.toAccount ta
            WHERE fa.owner.id = :ownerId OR ta.owner.id = :ownerId
            ORDER BY t.date DESC, t.id DESC
            """)
    List<Transfer> findAllByOwner(Long ownerId);

    @Query("""
            SELECT t FROM Transfer t
            JOIN FETCH t.fromAccount fa
            JOIN FETCH t.toAccount ta
            WHERE t.id = :id AND (fa.owner.id = :ownerId OR ta.owner.id = :ownerId)
            """)
    Optional<Transfer> findByIdAndOwner(Long id, Long ownerId);
}
