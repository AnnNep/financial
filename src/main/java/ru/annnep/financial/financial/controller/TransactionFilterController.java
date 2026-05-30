package ru.annnep.financial.financial.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.annnep.financial.financial.dto.TransactionFiltersResponse;
import ru.annnep.financial.financial.dto.TransferFilterOption;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.service.CategoryService;

@Tag(name = "Filters", description = "Опции для фильтрации транзакций")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/filters")
@RequiredArgsConstructor
public class TransactionFilterController {

    private final CategoryService categoryService;

    @Operation(
            summary = "Опции фильтрации транзакций",
            description = """
                    Возвращает все доступные категории (системные + пользовательские, с персональными оверрайдами)
                    и опцию переводов для фильтрации ленты транзакций.
                    Опциональный параметр `type` ограничивает список категорий по типу (`EXPENSE` или `INCOME`).
                    """,
            responses = {
                    @ApiResponse(responseCode = "200", description = "Опции фильтрации",
                            content = @Content(schema = @Schema(implementation = TransactionFiltersResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping
    public TransactionFiltersResponse getFilters(
            @AuthenticationPrincipal User user,
            @Parameter(description = "Фильтр категорий по типу: EXPENSE или INCOME")
            @RequestParam(required = false) CategoryType type) {
        return new TransactionFiltersResponse(
                categoryService.getAll(user, type),
                new TransferFilterOption()
        );
    }
}
