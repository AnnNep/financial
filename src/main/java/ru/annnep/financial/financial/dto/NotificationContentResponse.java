package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class NotificationContentResponse {

    private String title;
    private String body;
}
