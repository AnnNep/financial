package ru.annnep.financial.financial.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.annnep.financial.financial.dto.CategorySummaryProjection;
import ru.annnep.financial.financial.entity.Income;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface IncomeRepository extends JpaRepository<Income, Long> {

    @Query("SELECT i FROM Income i JOIN FETCH i.account a JOIN FETCH i.category WHERE a.owner.id = :ownerId ORDER BY i.date DESC, i.id DESC")
    List<Income> findAllByOwner(Long ownerId);

    /**
     * Доходы с SQL-уровневыми фильтрами и пагинацией. Аналог ExpenseRepository.findPageByOwnerFiltered.
     */
    @Query(nativeQuery = true,
            value = """
            SELECT i.* FROM incomes i
            JOIN accounts a ON a.id = i.account_id
            WHERE a.owner_id = :ownerId
            AND (CAST(:accountId AS BIGINT) IS NULL OR a.id = CAST(:accountId AS BIGINT))
            AND (CAST(:dateFrom AS TIMESTAMP) IS NULL OR i.date >= CAST(:dateFrom AS TIMESTAMP))
            AND (CAST(:dateTo AS TIMESTAMP) IS NULL OR i.date < CAST(:dateTo AS TIMESTAMP))
            AND (CAST(:amountFrom AS NUMERIC) IS NULL OR i.amount >= CAST(:amountFrom AS NUMERIC))
            AND (CAST(:amountTo AS NUMERIC) IS NULL OR i.amount <= CAST(:amountTo AS NUMERIC))
            AND (:categoryIdsCsv IS NULL OR i.category_id = ANY(string_to_array(:categoryIdsCsv, ',')::BIGINT[]))
            ORDER BY i.date DESC, i.id DESC
            """,
            countQuery = """
            SELECT COUNT(i.id) FROM incomes i
            JOIN accounts a ON a.id = i.account_id
            WHERE a.owner_id = :ownerId
            AND (CAST(:accountId AS BIGINT) IS NULL OR a.id = CAST(:accountId AS BIGINT))
            AND (CAST(:dateFrom AS TIMESTAMP) IS NULL OR i.date >= CAST(:dateFrom AS TIMESTAMP))
            AND (CAST(:dateTo AS TIMESTAMP) IS NULL OR i.date < CAST(:dateTo AS TIMESTAMP))
            AND (CAST(:amountFrom AS NUMERIC) IS NULL OR i.amount >= CAST(:amountFrom AS NUMERIC))
            AND (CAST(:amountTo AS NUMERIC) IS NULL OR i.amount <= CAST(:amountTo AS NUMERIC))
            AND (:categoryIdsCsv IS NULL OR i.category_id = ANY(string_to_array(:categoryIdsCsv, ',')::BIGINT[]))
            """)
    Page<Income> findPageByOwnerFiltered(
            @Param("ownerId")        Long ownerId,
            @Param("accountId")      Long accountId,
            @Param("dateFrom")       LocalDateTime dateFrom,
            @Param("dateTo")         LocalDateTime dateTo,
            @Param("amountFrom")     BigDecimal amountFrom,
            @Param("amountTo")       BigDecimal amountTo,
            @Param("categoryIdsCsv") String categoryIdsCsv,
            Pageable pageable
    );

    /**
     * Агрегированная статистика доходов по категориям для дашборда.
     */
    @Query(nativeQuery = true, value = """
            SELECT c.id          AS categoryId,
                   c.name        AS categoryName,
                   c.color       AS categoryColor,
                   c.type        AS categoryType,
                   SUM(i.amount) AS totalAmount,
                   COUNT(i.id)   AS transactionCount
            FROM incomes i
            JOIN accounts   a ON a.id = i.account_id
            JOIN categories c ON c.id = i.category_id
            WHERE a.owner_id = :ownerId
            AND (CAST(:accountId AS BIGINT) IS NULL OR a.id = CAST(:accountId AS BIGINT))
            AND (CAST(:dateFrom AS TIMESTAMP) IS NULL OR i.date >= CAST(:dateFrom AS TIMESTAMP))
            AND (CAST(:dateTo AS TIMESTAMP) IS NULL OR i.date < CAST(:dateTo AS TIMESTAMP))
            AND (:categoryIdsCsv IS NULL OR i.category_id = ANY(string_to_array(:categoryIdsCsv, ',')::BIGINT[]))
            GROUP BY c.id, c.name, c.color, c.type
            ORDER BY SUM(i.amount) DESC
            """)
    List<CategorySummaryProjection> findCategorySummary(
            @Param("ownerId")        Long ownerId,
            @Param("accountId")      Long accountId,
            @Param("dateFrom")       LocalDateTime dateFrom,
            @Param("dateTo")         LocalDateTime dateTo,
            @Param("categoryIdsCsv") String categoryIdsCsv
    );

    @Query("SELECT i FROM Income i JOIN FETCH i.account a JOIN FETCH i.category WHERE i.id = :id AND a.owner.id = :ownerId")
    Optional<Income> findByIdAndOwner(Long id, Long ownerId);

    @Query(nativeQuery = true, value = """
            SELECT MIN(i.date) FROM incomes i
            JOIN accounts a ON a.id = i.account_id
            WHERE a.owner_id = :ownerId
            AND (CAST(:accountId AS BIGINT) IS NULL OR a.id = CAST(:accountId AS BIGINT))
            """)
    java.time.LocalDateTime findMinDate(@Param("ownerId") Long ownerId, @Param("accountId") Long accountId);

    @Query(nativeQuery = true, value = """
            SELECT MAX(i.date) FROM incomes i
            JOIN accounts a ON a.id = i.account_id
            WHERE a.owner_id = :ownerId
            AND (CAST(:accountId AS BIGINT) IS NULL OR a.id = CAST(:accountId AS BIGINT))
            """)
    java.time.LocalDateTime findMaxDate(@Param("ownerId") Long ownerId, @Param("accountId") Long accountId);

    @Query("SELECT i FROM Income i JOIN FETCH i.account WHERE i.category.id = :categoryId")
    List<Income> findAllByCategoryId(Long categoryId);

    @Query("SELECT COUNT(i) FROM Income i JOIN i.account a WHERE a.owner.id = :ownerId")
    long countByOwner(Long ownerId);

    @Query("SELECT COALESCE(SUM(i.amount), 0) FROM Income i JOIN i.account a WHERE a.owner.id = :ownerId")
    BigDecimal sumAmountByOwner(Long ownerId);
}
