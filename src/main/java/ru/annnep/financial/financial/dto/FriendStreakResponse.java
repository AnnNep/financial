package ru.annnep.financial.financial.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Data
@AllArgsConstructor
public class FriendStreakResponse {
    private Long      userId;
    private String    username;
    private String    firstName;
    private String    lastName;
    private int       currentStreak;
    private LocalDate lastActivityDate;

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
}
