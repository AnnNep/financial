package ru.annnep.financial.financial.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalTime;

@Entity
@Table(name = "notification_settings")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "reminder_time", nullable = false)
    private LocalTime reminderTime;

    @Column(name = "streak_reminders", nullable = false)
    private boolean streakReminders;

    @Column(name = "achievement_notifications", nullable = false)
    private boolean achievementNotifications;

    @Column(name = "friend_notifications", nullable = false)
    private boolean friendNotifications;
}
