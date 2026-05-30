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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.annnep.financial.financial.dto.AccountRequest;
import ru.annnep.financial.financial.dto.AccountResponse;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.service.AccountService;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Tag(name = "Accounts", description = "Управление счетами пользователя (RUB)")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @Operation(
            summary = "Список счетов",
            description = "Возвращает все счета текущего пользователя. Счета других пользователей недоступны.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Список счетов"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping
    public List<AccountResponse> getAll(@AuthenticationPrincipal User user) {
        return accountService.getAll(user);
    }

    @Operation(
            summary = "Общая сумма по всем счетам",
            description = "Возвращает сумму балансов всех счетов пользователя в RUB.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Общая сумма",
                            content = @Content(schema = @Schema(implementation = BigDecimal.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping("/total")
    public BigDecimal getTotalBalance(@AuthenticationPrincipal User user) {
        return accountService.getTotalBalance(user);
    }

    @Operation(
            summary = "Получить счёт по ID",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Счёт найден",
                            content = @Content(schema = @Schema(implementation = AccountResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Счёт не найден или принадлежит другому пользователю", content = @Content)
            }
    )
    @GetMapping("/{id}")
    public AccountResponse getById(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID счёта") @PathVariable Long id) {
        return accountService.getById(user, id);
    }

    @Operation(
            summary = "Создать счёт",
            description = "Создаёт новый счёт. Поле `balance` опционально (по умолчанию 0).",
            responses = {
                    @ApiResponse(responseCode = "201", description = "Счёт создан",
                            content = @Content(schema = @Schema(implementation = AccountResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Название счёта не должно быть пустым", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @PostMapping
    public ResponseEntity<AccountResponse> create(
            @AuthenticationPrincipal User user,
            @RequestBody AccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accountService.create(user, request));
    }

    @Operation(
            summary = "Переименовать счёт",
            description = "Тело запроса: `{\"name\": \"Новое название\"}`.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Счёт переименован",
                            content = @Content(schema = @Schema(implementation = AccountResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Название не должно быть пустым", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Счёт не найден", content = @Content)
            }
    )
    @PatchMapping("/{id}/name")
    public AccountResponse rename(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID счёта") @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        return accountService.rename(user, id, body.get("name"));
    }

    @Operation(
            summary = "Установить баланс счёта",
            description = "Устанавливает точное значение баланса. " +
                    "Тело запроса: `{\"balance\": 15000.50}`. Допустимы отрицательные значения (кредит).",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Баланс обновлён",
                            content = @Content(schema = @Schema(implementation = AccountResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Баланс не должен быть null", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Счёт не найден", content = @Content)
            }
    )
    @PatchMapping("/{id}/balance")
    public AccountResponse setBalance(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID счёта") @PathVariable Long id,
            @RequestBody Map<String, BigDecimal> body) {
        return accountService.setBalance(user, id, body.get("balance"));
    }

    @Operation(
            summary = "Актуализировать баланс счёта",
            description = "Устанавливает точный баланс и автоматически создаёт компенсирующую транзакцию. " +
                    "Если новый баланс больше текущего — создаётся доход на разницу (категория «Разное»). " +
                    "Если меньше — создаётся расход на разницу (категория «Разное»). " +
                    "Тело запроса: `{\"balance\": 15000.50}`.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Баланс актуализирован",
                            content = @Content(schema = @Schema(implementation = AccountResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Баланс не должен быть null", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Счёт не найден", content = @Content)
            }
    )
    @PostMapping("/{id}/adjust")
    public AccountResponse adjustBalance(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID счёта") @PathVariable Long id,
            @RequestBody Map<String, BigDecimal> body) {
        return accountService.adjustBalance(user, id, body.get("balance"));
    }

    @Operation(
            summary = "Удалить счёт",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Счёт удалён"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Счёт не найден", content = @Content)
            }
    )
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID счёта") @PathVariable Long id) {
        accountService.delete(user, id);
        return ResponseEntity.noContent().build();
    }
}
