package ru.annnep.financial.financial.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import ru.annnep.financial.financial.entity.UserStreak;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Data
@AllArgsConstructor
public class StreakResponse {
    private Long      userId;
    private int       currentStreak;
    private LocalDate lastActivityDate;
    private int       streakResetCount;

    @JsonProperty("activeDays")
    public int getActiveDays() {
        return currentStreak;
    }

    @JsonProperty("isActive")
    public boolean isActive() {
        if (lastActivityDate == null || currentStreak == 0) return false;
        return ChronoUnit.DAYS.between(lastActivityDate, LocalDate.now()) <= 3;
    }

    @JsonProperty("daysUntilReset")
    public int getDaysUntilReset() {
        if (lastActivityDate == null) return 0;
        long daysSince = ChronoUnit.DAYS.between(lastActivityDate, LocalDate.now());
        return Math.max(0, (int) (3 - daysSince));
    }

    @JsonProperty("gracePeriodDays")
    public int getGracePeriodDays() {
        return 3;
    }

    public static StreakResponse from(UserStreak s) {
        return new StreakResponse(
                s.getUserId(),
                s.getCurrentStreak(),
                s.getLastActivityDate(),
                s.getStreakResetCount()
        );
    }

    public static StreakResponse empty(Long userId) {
        return new StreakResponse(userId, 0, null, 0);
    }
}
