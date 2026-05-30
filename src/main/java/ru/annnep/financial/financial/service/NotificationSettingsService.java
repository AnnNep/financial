package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.annnep.financial.financial.dto.NotificationSettingsRequest;
import ru.annnep.financial.financial.dto.NotificationSettingsResponse;
import ru.annnep.financial.financial.entity.NotificationSettings;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.repository.NotificationSettingsRepository;

import java.time.LocalTime;

@Service
@RequiredArgsConstructor
public class NotificationSettingsService {

    private final NotificationSettingsRepository settingsRepository;

    public NotificationSettingsResponse getSettings(User user) {
        NotificationSettings settings = settingsRepository.findByUserId(user.getId())
                .orElseGet(() -> createDefaults(user));
        return NotificationSettingsResponse.from(settings);
    }

    @Transactional
    public NotificationSettingsResponse updateSettings(User user, NotificationSettingsRequest request) {
        NotificationSettings settings = settingsRepository.findByUserId(user.getId())
                .orElseGet(() -> createDefaults(user));

        settings.setEnabled(request.isEnabled());
        settings.setReminderTime(request.getReminderTime());
        settings.setStreakReminders(request.isStreakReminders());
        settings.setAchievementNotifications(request.isAchievementNotifications());
        settings.setFriendNotifications(request.isFriendNotifications());

        settings = settingsRepository.save(settings);
        return NotificationSettingsResponse.from(settings);
    }

    private NotificationSettings createDefaults(User user) {
        return settingsRepository.save(NotificationSettings.builder()
                .user(user)
                .enabled(true)
                .reminderTime(LocalTime.of(20, 0))
                .streakReminders(true)
                .achievementNotifications(true)
                .friendNotifications(true)
                .build());
    }
}
