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
import ru.annnep.financial.financial.dto.AddFriendRequest;
import ru.annnep.financial.financial.dto.FriendResponse;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.service.FriendshipService;

import java.util.List;
import java.util.Map;

@Tag(name = "Friends", description = "Социальные связи между пользователями")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/friends")
@RequiredArgsConstructor
public class FriendshipController {

    private final FriendshipService friendshipService;

    @Operation(
            summary = "Список друзей",
            description = "Возвращает всех друзей текущего пользователя.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Список друзей"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping
    public List<FriendResponse> getAll(@AuthenticationPrincipal User user) {
        return friendshipService.getAll(user);
    }

    @Operation(
            summary = "Получить запись о дружбе по ID",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Запись найдена",
                            content = @Content(schema = @Schema(implementation = FriendResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Не найдена (нет или принадлежит другому пользователю)", content = @Content)
            }
    )
    @GetMapping("/{id}")
    public FriendResponse getById(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID записи о дружбе") @PathVariable Long id) {
        return friendshipService.getById(user, id);
    }

    @Operation(
            summary = "Добавить друга",
            description = "Добавляет другого пользователя системы в список друзей. " +
                    "Нельзя добавить самого себя или уже добавленного пользователя.",
            responses = {
                    @ApiResponse(responseCode = "201", description = "Друг добавлен",
                            content = @Content(schema = @Schema(implementation = FriendResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Нельзя добавить самого себя", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Пользователь не найден", content = @Content),
                    @ApiResponse(responseCode = "409", description = "Пользователь уже в списке друзей", content = @Content)
            }
    )
    @PostMapping
    public ResponseEntity<FriendResponse> add(
            @AuthenticationPrincipal User user,
            @RequestBody AddFriendRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(friendshipService.add(user, request));
    }

    @Operation(
            summary = "Удалить друга",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Друг удалён из списка"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Запись о дружбе не найдена", content = @Content)
            }
    )
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID записи о дружбе") @PathVariable Long id) {
        friendshipService.delete(user, id);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Добавить / убрать из избранных",
            description = "Тело запроса: `{\"favorite\": true}` или `{\"favorite\": false}`.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Статус обновлён",
                            content = @Content(schema = @Schema(implementation = FriendResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Запись о дружбе не найдена", content = @Content)
            }
    )
    @PatchMapping("/{id}/favorite")
    public FriendResponse setFavorite(
            @AuthenticationPrincipal User user,
            @Parameter(description = "ID записи о дружбе") @PathVariable Long id,
            @RequestBody Map<String, Boolean> body) {
        boolean favorite = Boolean.TRUE.equals(body.get("favorite"));
        return friendshipService.setFavorite(user, id, favorite);
    }
}
