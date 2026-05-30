package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.annnep.financial.financial.dto.NotificationResponse;
import ru.annnep.financial.financial.entity.Notification;
import ru.annnep.financial.financial.entity.NotificationSettings;
import ru.annnep.financial.financial.entity.NotificationType;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.repository.NotificationRepository;
import ru.annnep.financial.financial.repository.NotificationSettingsRepository;

import java.time.LocalDateTime;
import java.util.NoSuchElementException;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationSettingsRepository settingsRepository;
    private final SseEmitterService sseEmitterService;

    @Transactional
    public NotificationResponse createNotification(User user, NotificationType type,
                                                    String title, String body, String payload) {
        if (!isNotificationEnabled(user.getId(), type)) {
            return null;
        }

        Notification notification = Notification.builder()
                .user(user)
                .type(type)
                .title(title)
                .body(body)
                .payload(payload)
                .read(false)
                .build();

        notification = notificationRepository.save(notification);
        NotificationResponse response = NotificationResponse.from(notification);

        try {
            sseEmitterService.sendToUser(user.getId(), response);
        } catch (Exception e) {
            log.debug("SSE push failed for user {}: {}", user.getId(), e.getMessage());
        }

        return response;
    }

    public Page<NotificationResponse> getNotifications(Long userId, LocalDateTime since,
                                                        int page, int size) {
        PageRequest pageable = PageRequest.of(page, size);
        Page<Notification> notifications = since != null
                ? notificationRepository.findByUserIdAndCreatedAtAfterOrderByCreatedAtDesc(userId, since, pageable)
                : notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        return notifications.map(NotificationResponse::from);
    }

    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    public long getUnseenCount(Long userId) {
        return notificationRepository.countByUserIdAndSeenFalse(userId);
    }

    @Transactional
    public void markAllAsSeen(Long userId) {
        notificationRepository.markAllAsSeen(userId);
    }

    @Transactional
    public void markAsReadBatch(Long userId, java.util.List<Long> ids) {
        if (ids != null && !ids.isEmpty()) {
            notificationRepository.markAsReadBatch(userId, ids);
        }
    }

    @Transactional
    public void markAsRead(Long userId, Long notificationId) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new NoSuchElementException("Notification not found: " + notificationId));
        notification.setRead(true);
        notificationRepository.save(notification);
    }

    @Transactional
    public void markAllAsRead(Long userId) {
        notificationRepository.markAllAsRead(userId);
    }

    private boolean isNotificationEnabled(Long userId, NotificationType type) {
        return settingsRepository.findByUserId(userId)
                .map(settings -> switch (type) {
                    case ACHIEVEMENT -> settings.isAchievementNotifications();
                    case FRIEND_REQUEST -> settings.isFriendNotifications();
                    case STREAK_MILESTONE -> settings.isStreakReminders();
                })
                .orElse(true); // default: enabled if no settings record exists
    }
}
