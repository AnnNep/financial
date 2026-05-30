package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import ru.annnep.financial.financial.entity.UserAchievement;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class UserAchievementResponse {
    private Long achievementId;
    private String name;
    private String description;
    private boolean hasImage;
    private LocalDateTime grantedAt;

    public static UserAchievementResponse from(UserAchievement ua) {
        return new UserAchievementResponse(
                ua.getAchievement().getId(),
                ua.getAchievement().getName(),
                ua.getAchievement().getDescription(),
                ua.getAchievement().getImageData() != null && ua.getAchievement().getImageData().length > 0,
                ua.getGrantedAt()
        );
    }
}
