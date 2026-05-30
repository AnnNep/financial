package ru.annnep.financial.financial.dto;

import lombok.Data;

import java.time.LocalTime;

@Data
public class NotificationSettingsRequest {

    private boolean enabled;
    private LocalTime reminderTime;
    private boolean streakReminders;
    private boolean achievementNotifications;
    private boolean friendNotifications;
}
