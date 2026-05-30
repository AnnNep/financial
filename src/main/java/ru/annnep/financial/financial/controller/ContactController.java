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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.annnep.financial.financial.dto.ContactRequest;
import ru.annnep.financial.financial.dto.ContactResponse;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.service.ContactService;

import java.util.List;
import java.util.Map;

@Tag(name = "Contacts", description = "Управление личной адресной книгой")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/contacts")
@RequiredArgsConstructor
public class ContactController {

    private final ContactService contactService;

    @Operation(
            summary = "Список контактов",
            description = "Возвращает все контакты текущего пользователя. " +
                    "Опционально фильтрует по имени и/или фамилии (поиск без учёта регистра).",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Список контактов"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping
    public List<ContactResponse> getAll(
            @AuthenticationPrincipal User user,
            @Parameter(description = "Фильтр по имени (частичное совпадение)") @RequestParam(required = false) String firstName,
            @Parameter(description = "Фильтр по фамилии (частичное совпадение)") @RequestParam(required = false) String lastName) {
        return contactService.getAll(user, firstName, lastName);
    }

    @Operation(
            summary = "Получить контакт по ID",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Контакт найден",
                            content = @Content(schema = @Schema(implementation = ContactResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Контакт не найден", content = @Content)
            }
    )
    @GetMapping("/{id}")
    public ContactResponse getById(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID контакта") @PathVariable Long id) {
        return contactService.getById(user, id);
    }

    @Operation(
            summary = "Создать контакт",
            responses = {
                    @ApiResponse(responseCode = "201", description = "Контакт создан",
                            content = @Content(schema = @Schema(implementation = ContactResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @PostMapping
    public ResponseEntity<ContactResponse> create(
            @AuthenticationPrincipal User user,
            @RequestBody ContactRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(contactService.create(user, request));
    }

    @Operation(
            summary = "Обновить контакт",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Контакт обновлён",
                            content = @Content(schema = @Schema(implementation = ContactResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Контакт не найден", content = @Content)
            }
    )
    @PutMapping("/{id}")
    public ContactResponse update(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID контакта") @PathVariable Long id,
            @RequestBody ContactRequest request) {
        return contactService.update(user, id, request);
    }

    @Operation(
            summary = "Удалить контакт",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Контакт удалён"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Контакт не найден", content = @Content)
            }
    )
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID контакта") @PathVariable Long id) {
        contactService.delete(user, id);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Добавить / убрать из избранного",
            description = "Тело запроса: `{\"favorite\": true}` или `{\"favorite\": false}`.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Статус обновлён",
                            content = @Content(schema = @Schema(implementation = ContactResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Контакт не найден", content = @Content)
            }
    )
    @PatchMapping("/{id}/favorite")
    public ContactResponse setFavorite(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID контакта") @PathVariable Long id,
            @RequestBody Map<String, Boolean> body) {
        boolean favorite = Boolean.TRUE.equals(body.get("favorite"));
        return contactService.setFavorite(user, id, favorite);
    }
}
