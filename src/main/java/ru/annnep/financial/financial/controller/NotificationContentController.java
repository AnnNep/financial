package ru.annnep.financial.financial.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.annnep.financial.financial.dto.NotificationContentResponse;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.service.NotificationContentService;

@Tag(name = "Notification Content", description = "Контент для локальных уведомлений")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/notification-content")
@RequiredArgsConstructor
public class NotificationContentController {

    private final NotificationContentService contentService;

    @Operation(summary = "Персонализированный контент для локального push-уведомления")
    @GetMapping
    public NotificationContentResponse getContent(@AuthenticationPrincipal User user) {
        return contentService.getContent(user);
    }
}
