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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import ru.annnep.financial.financial.dto.FriendStreakResponse;
import ru.annnep.financial.financial.dto.StreakResponse;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.service.StreakService;

import java.util.List;

@Tag(name = "Streak", description = "Страйк пользователя (дни непрерывного ведения финансов)")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
public class StreakController {

    private final StreakService streakService;

    @Operation(
            summary = "Получить страйк пользователя",
            description = """
                    Возвращает текущий страйк пользователя — количество дней непрерывного ведения финансов.
                    Страйк сбрасывается, если пользователь не совершал операций более 3 дней.
                    Просматривать страйк можно у любого пользователя.
                    """,
            responses = {
                    @ApiResponse(responseCode = "200", description = "Данные страйка",
                            content = @Content(schema = @Schema(implementation = StreakResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Пользователь не найден", content = @Content)
            }
    )
    @GetMapping("/api/users/{userId}/streak")
    public StreakResponse getStreak(
            @Parameter(description = "ID пользователя") @PathVariable Long userId) {
        return streakService.getStreak(userId);
    }

    @Operation(summary = "Получить свой страйк")
    @GetMapping("/api/streaks/me")
    public StreakResponse getMyStreak(@AuthenticationPrincipal User user) {
        return streakService.getStreak(user.getId());
    }

    @Operation(summary = "Получить страйки друзей")
    @GetMapping("/api/streaks/friends")
    public List<FriendStreakResponse> getFriendsStreaks(@AuthenticationPrincipal User user) {
        return streakService.getFriendsStreaks(user.getId());
    }
}
