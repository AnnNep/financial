package ru.annnep.financial.financial.dto;

import lombok.Data;

@Data
public class QaNotificationRequest {
    private String type;
    private String title;
    private String body;
    private String payload;
}
