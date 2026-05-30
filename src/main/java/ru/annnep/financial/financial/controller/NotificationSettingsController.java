package ru.annnep.financial.financial.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ru.annnep.financial.financial.dto.NotificationSettingsRequest;
import ru.annnep.financial.financial.dto.NotificationSettingsResponse;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.service.NotificationSettingsService;

@Tag(name = "Notification Settings", description = "Настройки уведомлений")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/notification-settings")
@RequiredArgsConstructor
public class NotificationSettingsController {

    private final NotificationSettingsService settingsService;

    @Operation(summary = "Получить текущие настройки уведомлений")
    @GetMapping
    public NotificationSettingsResponse getSettings(@AuthenticationPrincipal User user) {
        return settingsService.getSettings(user);
    }

    @Operation(summary = "Обновить настройки уведомлений")
    @PutMapping
    public NotificationSettingsResponse updateSettings(@AuthenticationPrincipal User user,
                                                       @RequestBody NotificationSettingsRequest request) {
        return settingsService.updateSettings(user, request);
    }
}
