package ru.annnep.financial.financial.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.annnep.financial.financial.dto.CategoryRequest;
import ru.annnep.financial.financial.dto.CategoryResponse;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.service.CategoryService;

import java.util.List;

@Tag(name = "Categories", description = "Системные и пользовательские категории")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @Operation(
            summary = "Список доступных категорий",
            description = "Возвращает системные категории + собственные категории пользователя. " +
                    "Опциональный параметр `type` фильтрует по типу: `EXPENSE` или `INCOME`.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Список категорий"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping
    public List<CategoryResponse> getAll(
            @AuthenticationPrincipal User user,
            @Parameter(description = "Фильтр по типу: EXPENSE или INCOME")
            @RequestParam(required = false) CategoryType type) {
        return categoryService.getAll(user, type);
    }

    @Operation(
            summary = "Получить категорию по ID",
            description = "Доступ разрешён только к системным и собственным категориям.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Категория найдена",
                            content = @Content(schema = @Schema(implementation = CategoryResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Категория не найдена или принадлежит другому пользователю", content = @Content)
            }
    )
    @GetMapping("/{id}")
    public CategoryResponse getById(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID категории") @PathVariable Long id) {
        return categoryService.getById(user, id);
    }

    @Operation(
            summary = "Создать пользовательскую категорию",
            description = "Категория автоматически привязывается к текущему пользователю.",
            responses = {
                    @ApiResponse(responseCode = "201", description = "Категория создана",
                            content = @Content(schema = @Schema(implementation = CategoryResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Название не должно быть пустым", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @PostMapping
    public ResponseEntity<CategoryResponse> create(
            @AuthenticationPrincipal User user,
            @RequestBody CategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.create(user, request));
    }

    @Operation(
            summary = "Обновить пользовательскую категорию",
            description = "Системные категории изменять нельзя.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Категория обновлена",
                            content = @Content(schema = @Schema(implementation = CategoryResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Пустое название или попытка изменить системную категорию", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Категория не найдена", content = @Content)
            }
    )
    @RequestMapping(value = "/{id}", method = {RequestMethod.PUT, RequestMethod.PATCH})
    public CategoryResponse update(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID категории") @PathVariable Long id,
            @RequestBody CategoryRequest request) {
        return categoryService.update(user, id, request);
    }

    @Operation(
            summary = "Удалить пользовательскую категорию",
            description = "Системные категории удалять нельзя.",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Категория удалена"),
                    @ApiResponse(responseCode = "400", description = "Попытка удалить системную категорию", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Категория не найдена", content = @Content)
            }
    )
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID категории") @PathVariable Long id) {
        categoryService.delete(user, id);
        return ResponseEntity.noContent().build();
    }
}
