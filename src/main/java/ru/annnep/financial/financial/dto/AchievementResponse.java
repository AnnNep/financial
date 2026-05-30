package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import ru.annnep.financial.financial.entity.Achievement;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class AchievementResponse {
    private Long id;
    private String name;
    private String description;
    private boolean hasImage;
    private LocalDateTime createdAt;

    public static AchievementResponse from(Achievement a) {
        return new AchievementResponse(
                a.getId(),
                a.getName(),
                a.getDescription(),
                a.getImageData() != null && a.getImageData().length > 0,
                a.getCreatedAt()
        );
    }
}
