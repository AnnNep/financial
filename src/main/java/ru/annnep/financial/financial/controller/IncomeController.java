package ru.annnep.financial.financial.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import ru.annnep.financial.financial.dto.IncomeRequest;
import ru.annnep.financial.financial.dto.IncomeResponse;
import ru.annnep.financial.financial.dto.TransactionFilterRequest;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.service.IncomeService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "Incomes", description = "Доходы по счетам пользователя")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/incomes")
@RequiredArgsConstructor
public class IncomeController {

    private final IncomeService incomeService;

    @Operation(
            summary = "Список доходов с фильтрами",
            description = """
                    Возвращает доходы текущего пользователя. Все фильтры опциональны и комбинируются (AND):
                    - `accountId` — по счёту;
                    - `categoryIds` — по категориям (один или несколько ID, передаются повторно: `?categoryIds=1&categoryIds=2`);
                    - `categoryType` — по типу категории (`EXPENSE` или `INCOME`);
                    - `date` — конкретная дата (формат `yyyy-MM-dd`), перекрывает `dateFrom`/`dateTo`;
                    - `dateFrom` / `dateTo` — диапазон дат (включительно);
                    - `amountFrom` / `amountTo` — диапазон суммы.
                    """,
            responses = {
                    @ApiResponse(responseCode = "200", description = "Список доходов"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping
    public Page<IncomeResponse> getAll(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID счёта")           @RequestParam(required = false) Long accountId,
            @Parameter(description = "ID одной категории") @RequestParam(required = false) Long categoryId,
            @Parameter(description = "ID категорий (можно передать несколько)") @RequestParam(required = false) List<Long> categoryIds,
            @Parameter(description = "Тип категории")       @RequestParam(required = false) CategoryType categoryType,
            @Parameter(description = "Конкретная дата (yyyy-MM-dd)")
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Начало диапазона (yyyy-MM-dd)")
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @Parameter(description = "Конец диапазона (yyyy-MM-dd)")
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @Parameter(description = "Минимальная сумма") @RequestParam(required = false) BigDecimal amountFrom,
            @Parameter(description = "Максимальная сумма") @RequestParam(required = false) BigDecimal amountTo,
            @Parameter(description = "Номер страницы (0-based)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Размер страницы")          @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        List<Long> resolvedCategoryIds = mergeCategoryIds(categoryId, categoryIds);
        return incomeService.getAll(user, accountId, resolvedCategoryIds, categoryType, date, dateFrom, dateTo, amountFrom, amountTo, pageable);
    }

    @Operation(
            summary = "Фильтрация доходов (POST)",
            description = "Аналог GET /api/incomes с фильтрами, но параметры передаются в теле запроса. Все поля опциональны.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Список доходов"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @PostMapping("/filter")
    public Page<IncomeResponse> filter(
            @AuthenticationPrincipal User user,
            @RequestBody TransactionFilterRequest request,
            @Parameter(description = "Номер страницы (0-based)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Размер страницы")          @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return incomeService.getAll(
                user,
                request.getAccountId(),
                request.getCategoryIds(),
                null,
                null,
                request.getDateFrom(),
                request.getDateTo(),
                request.getAmountFrom(),
                request.getAmountTo(),
                pageable);
    }

    private static List<Long> mergeCategoryIds(Long categoryId, List<Long> categoryIds) {
        if (categoryId == null) return categoryIds;
        if (categoryIds == null || categoryIds.isEmpty()) return List.of(categoryId);
        java.util.Set<Long> merged = new java.util.LinkedHashSet<>(categoryIds);
        merged.add(categoryId);
        return List.copyOf(merged);
    }

    @Operation(
            summary = "Доходы по категории",
            description = """
                    Возвращает доходы по конкретной категории с пагинацией.
                    Используется при переходе с карточки категории на дашборде.

                    Все фильтры опциональны:
                    - `accountId` — только транзакции по конкретному счёту;
                    - `dateFrom` / `dateTo` — диапазон дат (формат `yyyy-MM-dd`);
                    - `amountFrom` / `amountTo` — диапазон суммы.
                    """,
            responses = {
                    @ApiResponse(responseCode = "200", description = "Список доходов"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping("/by-category/{categoryId}")
    public Page<IncomeResponse> getByCategory(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID категории") @PathVariable Long categoryId,
            @Parameter(description = "ID счёта (фильтр по счёту внутри категории)")
                @RequestParam(required = false) Long accountId,
            @Parameter(description = "Минимальная сумма") @RequestParam(required = false) BigDecimal amountFrom,
            @Parameter(description = "Максимальная сумма") @RequestParam(required = false) BigDecimal amountTo,
            @Parameter(description = "Начало диапазона (yyyy-MM-dd)")
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @Parameter(description = "Конец диапазона (yyyy-MM-dd)")
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @Parameter(description = "Номер страницы (0-based)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Размер страницы")          @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return incomeService.getAll(user, accountId, List.of(categoryId), null, null, dateFrom, dateTo, amountFrom, amountTo, pageable);
    }

    @Operation(
            summary = "Получить доход по ID",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Доход найден",
                            content = @Content(schema = @Schema(implementation = IncomeResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Доход не найден или принадлежит другому пользователю", content = @Content)
            }
    )
    @GetMapping("/{id}")
    public IncomeResponse getById(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID дохода") @PathVariable Long id) {
        return incomeService.getById(user, id);
    }

    @Operation(
            summary = "Создать доход",
            description = "Поле `date` опционально — по умолчанию текущие дата и время. Поле `comment` опционально. При создании баланс счёта увеличивается на сумму дохода.",
            responses = {
                    @ApiResponse(responseCode = "201", description = "Доход создан",
                            content = @Content(schema = @Schema(implementation = IncomeResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Ошибка валидации", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Счёт или категория не найдены", content = @Content)
            }
    )
    @PostMapping
    public ResponseEntity<IncomeResponse> create(
            @AuthenticationPrincipal User user,
            @RequestBody IncomeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(incomeService.create(user, request));
    }

    @Operation(
            summary = "Обновить доход",
            description = "Можно изменить счёт, категорию, сумму, комментарий и дату. Баланс счёта пересчитывается автоматически.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Доход обновлён",
                            content = @Content(schema = @Schema(implementation = IncomeResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Ошибка валидации", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Доход, счёт или категория не найдены", content = @Content)
            }
    )
    @PutMapping("/{id}")
    public IncomeResponse update(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID дохода") @PathVariable Long id,
            @RequestBody IncomeRequest request) {
        return incomeService.update(user, id, request);
    }

    @Operation(
            summary = "Удалить доход",
            description = "При удалении баланс счёта уменьшается на сумму дохода.",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Доход удалён"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Доход не найден", content = @Content)
            }
    )
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID дохода") @PathVariable Long id) {
        incomeService.delete(user, id);
        return ResponseEntity.noContent().build();
    }
}
