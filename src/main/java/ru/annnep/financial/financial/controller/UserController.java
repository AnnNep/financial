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
import org.springframework.security.access.prepost.PreAuthorize;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.annnep.financial.financial.dto.UpdateProfileRequest;
import ru.annnep.financial.financial.dto.UserProfileResponse;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.repository.FriendshipRepository;
import ru.annnep.financial.financial.service.AvatarService;
import ru.annnep.financial.financial.service.UserService;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Tag(name = "Users", description = "Управление пользователями и просмотр профилей")
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final AvatarService avatarService;
    private final FriendshipRepository friendshipRepository;

    @Operation(
            summary = "Список всех пользователей",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "200", description = "Список пользователей"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping
    public List<User> getAll() {
        return userService.getAll();
    }

    @Operation(
            summary = "Поиск пользователей",
            description = "Поиск по имени, фамилии или username (частичное совпадение, без учёта регистра). " +
                    "Текущий пользователь исключается из результатов.",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "200", description = "Результаты поиска"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping("/search")
    public List<UserProfileResponse> search(
            @AuthenticationPrincipal User currentUser,
            @Parameter(description = "Строка поиска") @RequestParam String query) {
        Set<Long> friendIds = friendshipRepository
                .findAllByOwnerIdOrderByCreatedAtDesc(currentUser.getId())
                .stream()
                .map(f -> f.getFriend().getId())
                .collect(Collectors.toSet());

        return userService.search(query).stream()
                .filter(u -> !u.getId().equals(currentUser.getId()))
                .map(u -> UserProfileResponse.from(u, avatarService.exists(u.getId()), friendIds.contains(u.getId())))
                .toList();
    }

    @Operation(
            summary = "Мой профиль",
            description = "Возвращает профиль текущего авторизованного пользователя.",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "200", description = "Профиль текущего пользователя",
                            content = @Content(schema = @Schema(implementation = UserProfileResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @GetMapping("/me")
    public UserProfileResponse getMe(@AuthenticationPrincipal User user) {
        return UserProfileResponse.from(user, avatarService.exists(user.getId()));
    }

    @Operation(
            summary = "Обновить мой профиль",
            description = "Обновляет email, firstName, lastName текущего пользователя. Поля необязательны — передавайте только те, которые нужно изменить.",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "200", description = "Профиль обновлён",
                            content = @Content(schema = @Schema(implementation = UserProfileResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Email уже занят", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @PatchMapping("/me")
    public UserProfileResponse updateMe(@AuthenticationPrincipal User user,
                                        @RequestBody UpdateProfileRequest request) {
        User updated = userService.updateProfile(user.getId(), request);
        return UserProfileResponse.from(updated, avatarService.exists(updated.getId()));
    }

    @Operation(
            summary = "Профиль пользователя по ID",
            description = "Возвращает публичный профиль пользователя: имя, фамилия, наличие аватара.",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "200", description = "Профиль пользователя",
                            content = @Content(schema = @Schema(implementation = UserProfileResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Пользователь не найден", content = @Content)
            }
    )
    @GetMapping("/{id}")
    public UserProfileResponse getById(
            @Parameter(description = "ID пользователя") @PathVariable Long id) {
        User user = userService.getById(id);
        return UserProfileResponse.from(user, avatarService.exists(id));
    }

    @Operation(
            summary = "Создать пользователя (admin)",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "201", description = "Пользователь создан"),
                    @ApiResponse(responseCode = "400", description = "Имя пользователя или email уже заняты", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content)
            }
    )
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public User create(@RequestBody User user) {
        return userService.create(user);
    }

    @Operation(
            summary = "Обновить пользователя (admin)",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "200", description = "Пользователь обновлён"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Пользователь не найден", content = @Content)
            }
    )
    @PutMapping("/{id}")
    public User update(
            @Parameter(description = "ID пользователя") @PathVariable Long id,
            @RequestBody User user) {
        return userService.update(id, user);
    }

    @Operation(
            summary = "Удалить пользователя (admin)",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "204", description = "Пользователь удалён"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Пользователь не найден", content = @Content)
            }
    )
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @Parameter(description = "ID пользователя") @PathVariable Long id) {
        userService.delete(id);
    }

    @Operation(
            summary = "Заблокировать пользователя (admin)",
            description = "Устанавливает enabled=false. Заблокированный пользователь не может войти в систему.",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "204", description = "Пользователь заблокирован"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Недостаточно прав", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Пользователь не найден", content = @Content)
            }
    )
    @PutMapping("/{id}/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void disable(@Parameter(description = "ID пользователя") @PathVariable Long id) {
        userService.setEnabled(id, false);
    }

    @Operation(
            summary = "Разблокировать пользователя (admin)",
            description = "Устанавливает enabled=true.",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "204", description = "Пользователь разблокирован"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Недостаточно прав", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Пользователь не найден", content = @Content)
            }
    )
    @PutMapping("/{id}/enable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void enable(@Parameter(description = "ID пользователя") @PathVariable Long id) {
        userService.setEnabled(id, true);
    }
}
