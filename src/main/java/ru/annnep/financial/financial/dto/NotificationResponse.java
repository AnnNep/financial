package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import ru.annnep.financial.financial.entity.Notification;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class NotificationResponse {

    private Long id;
    private String type;
    private String title;
    private String body;
    private String payload;
    private boolean read;
    private boolean seen;
    private LocalDateTime createdAt;

    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(
                n.getId(),
                n.getType().name(),
                n.getTitle(),
                n.getBody(),
                n.getPayload(),
                n.isRead(),
                n.isSeen(),
                n.getCreatedAt()
        );
    }
}
