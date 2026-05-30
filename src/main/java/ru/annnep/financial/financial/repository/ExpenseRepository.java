package ru.annnep.financial.financial.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.annnep.financial.financial.dto.CategorySummaryProjection;
import ru.annnep.financial.financial.entity.Expense;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    /**
     * Все расходы владельца с JOIN FETCH — используется только там, где нужен полный список
     * без пагинации (например, экспорт). Для пагинации использовать findPageByOwnerFiltered.
     */
    @Query("""
            SELECT e FROM Expense e
            JOIN FETCH e.account a
            JOIN FETCH e.category
            WHERE a.owner.id = :ownerId
            ORDER BY e.date DESC, e.id DESC
            """)
    List<Expense> findAllByOwner(Long ownerId);

    /**
     * Расходы с SQL-уровневыми фильтрами и пагинацией.
     *
     * <p>Нативный запрос с явным PostgreSQL-кастингом решает проблему определения типа
     * NULL-параметров (JDBC не может вывести тип `?` при значении NULL без явного CAST).
     *
     * <p>categoryIdsCsv — CSV-строка из ID категорий (например, "1,2,3") или NULL если нет фильтра.
     * Передаётся через string_to_array+::BIGINT[] чтобы избежать проблем с пустым IN-списком.
     *
     * <p>@BatchSize на Account и Category устраняет N+1 при маппинге в DTO
     * (ленивые прокси загружаются пакетами через WHERE id IN (...)).
     */
    @Query(nativeQuery = true,
            value = """
            SELECT e.* FROM expenses e
            JOIN accounts a ON a.id = e.account_id
            WHERE a.owner_id = :ownerId
            AND (CAST(:accountId AS BIGINT) IS NULL OR a.id = CAST(:accountId AS BIGINT))
            AND (CAST(:dateFrom AS TIMESTAMP) IS NULL OR e.date >= CAST(:dateFrom AS TIMESTAMP))
            AND (CAST(:dateTo AS TIMESTAMP) IS NULL OR e.date < CAST(:dateTo AS TIMESTAMP))
            AND (CAST(:amountFrom AS NUMERIC) IS NULL OR e.amount >= CAST(:amountFrom AS NUMERIC))
            AND (CAST(:amountTo AS NUMERIC) IS NULL OR e.amount <= CAST(:amountTo AS NUMERIC))
            AND (:categoryIdsCsv IS NULL OR e.category_id = ANY(string_to_array(:categoryIdsCsv, ',')::BIGINT[]))
            ORDER BY e.date DESC, e.id DESC
            """,
            countQuery = """
            SELECT COUNT(e.id) FROM expenses e
            JOIN accounts a ON a.id = e.account_id
            WHERE a.owner_id = :ownerId
            AND (CAST(:accountId AS BIGINT) IS NULL OR a.id = CAST(:accountId AS BIGINT))
            AND (CAST(:dateFrom AS TIMESTAMP) IS NULL OR e.date >= CAST(:dateFrom AS TIMESTAMP))
            AND (CAST(:dateTo AS TIMESTAMP) IS NULL OR e.date < CAST(:dateTo AS TIMESTAMP))
            AND (CAST(:amountFrom AS NUMERIC) IS NULL OR e.amount >= CAST(:amountFrom AS NUMERIC))
            AND (CAST(:amountTo AS NUMERIC) IS NULL OR e.amount <= CAST(:amountTo AS NUMERIC))
            AND (:categoryIdsCsv IS NULL OR e.category_id = ANY(string_to_array(:categoryIdsCsv, ',')::BIGINT[]))
            """)
    Page<Expense> findPageByOwnerFiltered(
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
     * Агрегированная статистика расходов по категориям для дашборда.
     *
     * <p>Возвращает одну строку на категорию с суммой и количеством транзакций.
     * Фильтры опциональны: NULL = не применять.
     * categoryIdsCsv — CSV-строка IDs или NULL.
     */
    @Query(nativeQuery = true, value = """
            SELECT c.id          AS categoryId,
                   c.name        AS categoryName,
                   c.color       AS categoryColor,
                   c.type        AS categoryType,
                   SUM(e.amount) AS totalAmount,
                   COUNT(e.id)   AS transactionCount
            FROM expenses e
            JOIN accounts   a ON a.id = e.account_id
            JOIN categories c ON c.id = e.category_id
            WHERE a.owner_id = :ownerId
            AND (CAST(:accountId AS BIGINT) IS NULL OR a.id = CAST(:accountId AS BIGINT))
            AND (CAST(:dateFrom AS TIMESTAMP) IS NULL OR e.date >= CAST(:dateFrom AS TIMESTAMP))
            AND (CAST(:dateTo AS TIMESTAMP) IS NULL OR e.date < CAST(:dateTo AS TIMESTAMP))
            AND (:categoryIdsCsv IS NULL OR e.category_id = ANY(string_to_array(:categoryIdsCsv, ',')::BIGINT[]))
            GROUP BY c.id, c.name, c.color, c.type
            ORDER BY SUM(e.amount) DESC
            """)
    List<CategorySummaryProjection> findCategorySummary(
            @Param("ownerId")        Long ownerId,
            @Param("accountId")      Long accountId,
            @Param("dateFrom")       LocalDateTime dateFrom,
            @Param("dateTo")         LocalDateTime dateTo,
            @Param("categoryIdsCsv") String categoryIdsCsv
    );

    @Query("""
            SELECT e FROM Expense e
            JOIN FETCH e.account a
            JOIN FETCH e.category
            WHERE e.id = :id AND a.owner.id = :ownerId
            """)
    Optional<Expense> findByIdAndOwner(Long id, Long ownerId);

    @Query(nativeQuery = true, value = """
            SELECT MIN(e.date) FROM expenses e
            JOIN accounts a ON a.id = e.account_id
            WHERE a.owner_id = :ownerId
            AND (CAST(:accountId AS BIGINT) IS NULL OR a.id = CAST(:accountId AS BIGINT))
            """)
    java.time.LocalDateTime findMinDate(@Param("ownerId") Long ownerId, @Param("accountId") Long accountId);

    @Query(nativeQuery = true, value = """
            SELECT MAX(e.date) FROM expenses e
            JOIN accounts a ON a.id = e.account_id
            WHERE a.owner_id = :ownerId
            AND (CAST(:accountId AS BIGINT) IS NULL OR a.id = CAST(:accountId AS BIGINT))
            """)
    java.time.LocalDateTime findMaxDate(@Param("ownerId") Long ownerId, @Param("accountId") Long accountId);

    @Query("SELECT e FROM Expense e JOIN FETCH e.account WHERE e.category.id = :categoryId")
    List<Expense> findAllByCategoryId(Long categoryId);

    @Query("SELECT COUNT(e) FROM Expense e JOIN e.account a WHERE a.owner.id = :ownerId")
    long countByOwner(Long ownerId);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expense e JOIN e.account a JOIN e.category c WHERE a.owner.id = :ownerId AND c.name = :categoryName AND e.date >= :from AND e.date < :to")
    BigDecimal sumByCategoryAndOwnerBetween(@Param("ownerId") Long ownerId, @Param("categoryName") String categoryName, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
