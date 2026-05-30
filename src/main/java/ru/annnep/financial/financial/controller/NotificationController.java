package ru.annnep.financial.financial.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import ru.annnep.financial.financial.dto.NotificationResponse;
import ru.annnep.financial.financial.dto.UnreadCountResponse;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.service.NotificationService;
import ru.annnep.financial.financial.service.SseEmitterService;

import java.time.LocalDateTime;

@Tag(name = "Notifications", description = "Уведомления пользователя")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final SseEmitterService sseEmitterService;

    @Operation(summary = "SSE-поток уведомлений в реальном времени")
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal User user) {
        return sseEmitterService.createEmitter(user.getId());
    }

    @Operation(summary = "Список уведомлений (с пагинацией)")
    @GetMapping
    public Page<NotificationResponse> getAll(
            @AuthenticationPrincipal User user,
            @Parameter(description = "Фильтр: уведомления после указанной даты")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime since,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return notificationService.getNotifications(user.getId(), since, page, size);
    }

    @Operation(summary = "Количество непрочитанных уведомлений")
    @GetMapping("/unread-count")
    public UnreadCountResponse getUnreadCount(@AuthenticationPrincipal User user) {
        return new UnreadCountResponse(notificationService.getUnreadCount(user.getId()));
    }

    @Operation(summary = "Пометить уведомление как прочитанное")
    @PutMapping("/{id}/read")
    public ResponseEntity<Void> markAsRead(@AuthenticationPrincipal User user,
                                           @PathVariable Long id) {
        notificationService.markAsRead(user.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Пометить все уведомления как прочитанные")
    @PutMapping("/read-all")
    public ResponseEntity<Void> markAllAsRead(@AuthenticationPrincipal User user) {
        notificationService.markAllAsRead(user.getId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Количество непросмотренных уведомлений (для бейджа)")
    @GetMapping("/unseen-count")
    public UnreadCountResponse getUnseenCount(@AuthenticationPrincipal User user) {
        return new UnreadCountResponse(notificationService.getUnseenCount(user.getId()));
    }

    @Operation(summary = "Пометить все уведомления как просмотренные")
    @PutMapping("/seen-all")
    public ResponseEntity<Void> markAllAsSeen(@AuthenticationPrincipal User user) {
        notificationService.markAllAsSeen(user.getId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Пометить пачку уведомлений как прочитанные (viewport)")
    @PutMapping("/read-batch")
    public ResponseEntity<Void> markAsReadBatch(@AuthenticationPrincipal User user,
                                                 @RequestBody java.util.List<Long> ids) {
        notificationService.markAsReadBatch(user.getId(), ids);
        return ResponseEntity.noContent().build();
    }
}
