package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.annnep.financial.financial.dto.CategorySummaryProjection;
import ru.annnep.financial.financial.dto.CategorySummaryResponse;
import ru.annnep.financial.financial.dto.DateRangeResponse;
import ru.annnep.financial.financial.dto.TransactionCategorySummary;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.entity.UserCategoryOverride;
import ru.annnep.financial.financial.repository.ExpenseRepository;
import ru.annnep.financial.financial.repository.IncomeRepository;
import ru.annnep.financial.financial.repository.UserCategoryOverrideRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Objects;
import java.util.stream.Stream;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatisticsService {

    private final ExpenseRepository              expenseRepository;
    private final IncomeRepository               incomeRepository;
    private final UserCategoryOverrideRepository overrideRepository;

    /**
     * Статистика расходов по категориям с фильтрами.
     * Использует единственный SQL GROUP BY запрос — масштабируется на любое число транзакций.
     *
     * @param accountId   фильтр по счёту; null = все счета (режим «копилка»)
     * @param categoryIds фильтр по категориям; null/empty = все категории
     * @param dateFrom    начало периода (включительно); null = с начала времён
     * @param dateTo      конец периода (включительно); null = по текущий момент
     */
    public List<CategorySummaryResponse> getExpensesByCategory(
            User user,
            Long accountId,
            List<Long> categoryIds,
            LocalDate dateFrom,
            LocalDate dateTo) {

        Map<Long, UserCategoryOverride> overrides = loadOverrides(user);
        String csv = toCsv(categoryIds);
        LocalDateTime from = dateFrom != null ? dateFrom.atStartOfDay()            : null;
        LocalDateTime to   = dateTo   != null ? dateTo.plusDays(1).atStartOfDay()  : null;

        return expenseRepository.findCategorySummary(user.getId(), accountId, from, to, csv)
                .stream()
                .map(p -> toResponse(p, overrides))
                .toList();
    }

    /**
     * Статистика доходов по категориям с фильтрами.
     */
    public List<CategorySummaryResponse> getIncomesByCategory(
            User user,
            Long accountId,
            List<Long> categoryIds,
            LocalDate dateFrom,
            LocalDate dateTo) {

        Map<Long, UserCategoryOverride> overrides = loadOverrides(user);
        String csv = toCsv(categoryIds);
        LocalDateTime from = dateFrom != null ? dateFrom.atStartOfDay()            : null;
        LocalDateTime to   = dateTo   != null ? dateTo.plusDays(1).atStartOfDay()  : null;

        return incomeRepository.findCategorySummary(user.getId(), accountId, from, to, csv)
                .stream()
                .map(p -> toResponse(p, overrides))
                .toList();
    }

    /**
     * Единый дашборд: расходы и доходы по категориям за один запрос.
     * accountId и dateFrom/dateTo применяются к обоим спискам.
     */
    public TransactionCategorySummary getSummary(
            User user,
            Long accountId,
            LocalDate dateFrom,
            LocalDate dateTo) {

        return new TransactionCategorySummary(
                getExpensesByCategory(user, accountId, null, dateFrom, dateTo),
                getIncomesByCategory (user, accountId, null, dateFrom, dateTo)
        );
    }

    /**
     * Диапазон дат транзакций пользователя (расходы + доходы).
     * firstDate — самая ранняя дата, lastDate — самая поздняя.
     * Оба поля null, если транзакций нет.
     */
    public DateRangeResponse getDateRange(User user, Long accountId) {
        LocalDateTime expMin = expenseRepository.findMinDate(user.getId(), accountId);
        LocalDateTime expMax = expenseRepository.findMaxDate(user.getId(), accountId);
        LocalDateTime incMin = incomeRepository.findMinDate(user.getId(), accountId);
        LocalDateTime incMax = incomeRepository.findMaxDate(user.getId(), accountId);

        LocalDate firstDate = Stream.of(expMin, incMin)
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .map(LocalDateTime::toLocalDate)
                .orElse(null);

        LocalDate lastDate = Stream.of(expMax, incMax)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .map(LocalDateTime::toLocalDate)
                .orElse(null);

        return new DateRangeResponse(firstDate, lastDate);
    }

    // ── private helpers ───────────────────────────────────────────────────────

    private CategorySummaryResponse toResponse(CategorySummaryProjection p,
                                               Map<Long, UserCategoryOverride> overrides) {
        UserCategoryOverride ov = overrides.get(p.getCategoryId());
        String name  = ov != null && ov.getName()  != null ? ov.getName()  : p.getCategoryName();
        String color = ov != null && ov.getColor() != null ? ov.getColor() : p.getCategoryColor();
        return new CategorySummaryResponse(
                p.getCategoryId(),
                name,
                color,
                CategoryType.valueOf(p.getCategoryType()),
                p.getTotalAmount(),
                p.getTransactionCount()
        );
    }

    private Map<Long, UserCategoryOverride> loadOverrides(User user) {
        return overrideRepository.findAllByUserId(user.getId())
                .stream()
                .collect(Collectors.toMap(o -> o.getCategory().getId(), Function.identity()));
    }

    private static String toCsv(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return null;
        return ids.stream().map(Object::toString).collect(Collectors.joining(","));
    }
}
