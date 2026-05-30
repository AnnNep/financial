package ru.annnep.financial.financial.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.annnep.financial.financial.dto.CategorySummaryResponse;
import ru.annnep.financial.financial.dto.DateRangeResponse;
import ru.annnep.financial.financial.dto.TransactionCategorySummary;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.service.StatisticsService;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Statistics", description = "Агрегированная статистика расходов и доходов по категориям для дашборда")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/statistics")
@RequiredArgsConstructor
public class StatisticsController {

    private final StatisticsService statisticsService;

    @Operation(
            summary = "Диапазон дат транзакций",
            description = """
                    Возвращает самую раннюю и самую позднюю даты среди расходов и доходов пользователя.
                    Используется для инициализации date-picker на дашборде.
                    Если транзакций нет — оба поля `null`.
                    `accountId` опционален: без него учитываются все счета.
                    """,
            responses = {
                    @ApiResponse(responseCode = "200", description = "Диапазон дат"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping("/date-range")
    public DateRangeResponse getDateRange(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID счёта (null = все счета)")
                @RequestParam(required = false) Long accountId) {
        return statisticsService.getDateRange(user, accountId);
    }

    @Operation(
            summary = "Расходы по категориям",
            description = """
                    Возвращает список категорий расходов с суммой и количеством транзакций за период.
                    Используется для отображения карточек категорий на дашборде.

                    Все фильтры опциональны:
                    - `accountId` — фильтр по счёту; без него — данные по всем счетам (режим «копилка»);
                    - `categoryIds` — фильтр по конкретным категориям;
                    - `dateFrom` / `dateTo` — диапазон дат включительно (формат `yyyy-MM-dd`).

                    Результат отсортирован по `totalAmount` по убыванию.
                    """,
            responses = {
                    @ApiResponse(responseCode = "200", description = "Список статистики по категориям"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping("/expenses/by-category")
    public List<CategorySummaryResponse> getExpensesByCategory(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID счёта (null = все счета)")
                @RequestParam(required = false) Long accountId,
            @Parameter(description = "ID категорий (повторяется: ?categoryIds=1&categoryIds=2)")
                @RequestParam(required = false) List<Long> categoryIds,
            @Parameter(description = "Начало периода (yyyy-MM-dd включительно)")
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @Parameter(description = "Конец периода (yyyy-MM-dd включительно)")
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        return statisticsService.getExpensesByCategory(user, accountId, categoryIds, dateFrom, dateTo);
    }

    @Operation(
            summary = "Доходы по категориям",
            description = """
                    Аналог /expenses/by-category, но для доходов.
                    Результат отсортирован по `totalAmount` по убыванию.
                    """,
            responses = {
                    @ApiResponse(responseCode = "200", description = "Список статистики по категориям"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping("/incomes/by-category")
    public List<CategorySummaryResponse> getIncomesByCategory(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID счёта (null = все счета)")
                @RequestParam(required = false) Long accountId,
            @Parameter(description = "ID категорий (повторяется: ?categoryIds=1&categoryIds=2)")
                @RequestParam(required = false) List<Long> categoryIds,
            @Parameter(description = "Начало периода (yyyy-MM-dd включительно)")
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @Parameter(description = "Конец периода (yyyy-MM-dd включительно)")
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        return statisticsService.getIncomesByCategory(user, accountId, categoryIds, dateFrom, dateTo);
    }

    @Operation(
            summary = "Сводная статистика (расходы + доходы за один запрос)",
            description = """
                    Возвращает расходы и доходы по категориям одним запросом.
                    Удобен для первичной загрузки дашборда.

                    Фильтры `accountId` и `dateFrom`/`dateTo` применяются к обоим спискам.
                    Для фильтрации по конкретным категориям используйте раздельные эндпоинты
                    `/expenses/by-category` и `/incomes/by-category`.
                    """,
            responses = {
                    @ApiResponse(responseCode = "200", description = "Сводная статистика"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping("/summary")
    public TransactionCategorySummary getSummary(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID счёта (null = все счета)")
                @RequestParam(required = false) Long accountId,
            @Parameter(description = "Начало периода (yyyy-MM-dd включительно)")
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @Parameter(description = "Конец периода (yyyy-MM-dd включительно)")
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        return statisticsService.getSummary(user, accountId, dateFrom, dateTo);
    }
}
