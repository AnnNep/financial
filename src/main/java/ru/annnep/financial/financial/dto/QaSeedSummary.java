package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
public class QaSeedSummary {
    private QaUserResponse user;
    private List<Long> accountIds;
    private int expensesCreated;
    private int incomesCreated;
    private int transfersCreated;
    private List<Long> customCategoryIds;
    private int contactsCreated;
    private int notificationsCreated;
    private int activeDays;
}
