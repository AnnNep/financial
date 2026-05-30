package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import ru.annnep.financial.financial.entity.NotificationSettings;

import java.time.LocalTime;

@Data
@AllArgsConstructor
public class NotificationSettingsResponse {

    private boolean enabled;
    private LocalTime reminderTime;
    private boolean streakReminders;
    private boolean achievementNotifications;
    private boolean friendNotifications;

    public static NotificationSettingsResponse from(NotificationSettings s) {
        return new NotificationSettingsResponse(
                s.isEnabled(),
                s.getReminderTime(),
                s.isStreakReminders(),
                s.isAchievementNotifications(),
                s.isFriendNotifications()
        );
    }
}
