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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.annnep.financial.financial.dto.TransferRequest;
import ru.annnep.financial.financial.dto.TransferResponse;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.service.TransferService;

import java.util.List;

@Tag(name = "Transfers", description = "Переводы между счетами пользователя")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/transfers")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;

    @Operation(
            summary = "Список переводов",
            description = "Возвращает все переводы текущего пользователя.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Список переводов"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping
    public List<TransferResponse> getAll(@AuthenticationPrincipal User user) {
        return transferService.getAll(user);
    }

    @Operation(
            summary = "Получить перевод по ID",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Перевод найден",
                            content = @Content(schema = @Schema(implementation = TransferResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Перевод не найден", content = @Content)
            }
    )
    @GetMapping("/{id}")
    public TransferResponse getById(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID перевода") @PathVariable Long id) {
        return transferService.getById(user, id);
    }

    @Operation(
            summary = "Создать перевод",
            description = "Переводит средства с одного счёта на другой. Оба счёта должны принадлежать текущему пользователю.",
            responses = {
                    @ApiResponse(responseCode = "201", description = "Перевод выполнен",
                            content = @Content(schema = @Schema(implementation = TransferResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Ошибка валидации", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Счёт не найден", content = @Content)
            }
    )
    @PostMapping
    public ResponseEntity<TransferResponse> create(
            @AuthenticationPrincipal User user,
            @RequestBody TransferRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(transferService.create(user, request));
    }

    @Operation(
            summary = "Обновить перевод",
            description = "Пересчитывает балансы счетов: откатывает старый перевод и применяет новый.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Перевод обновлён",
                            content = @Content(schema = @Schema(implementation = TransferResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Ошибка валидации", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Перевод или счёт не найден", content = @Content)
            }
    )
    @PutMapping("/{id}")
    public TransferResponse update(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID перевода") @PathVariable Long id,
            @RequestBody TransferRequest request) {
        return transferService.update(user, id, request);
    }

    @Operation(
            summary = "Удалить перевод",
            description = "Удаляет перевод и откатывает балансы счетов.",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Перевод удалён"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Перевод не найден", content = @Content)
            }
    )
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID перевода") @PathVariable Long id) {
        transferService.delete(user, id);
        return ResponseEntity.noContent().build();
    }
}
