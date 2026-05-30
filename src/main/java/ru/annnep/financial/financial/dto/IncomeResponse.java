package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.entity.Income;
import ru.annnep.financial.financial.entity.UserCategoryOverride;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class IncomeResponse {
    private Long id;
    private Long accountId;
    private String accountName;
    private Long categoryId;
    private String categoryName;
    private boolean categorySystem;
    private CategoryType categoryType;
    private String categoryColor;
    private BigDecimal amount;
    private String comment;
    private LocalDateTime date;
    private LocalDateTime createdAt;

    public static IncomeResponse from(Income i, UserCategoryOverride override) {
        String name  = i.getCategory().getName();
        String color = i.getCategory().getColor();
        if (override != null) {
            if (override.getName()  != null) name  = override.getName();
            if (override.getColor() != null) color = override.getColor();
        }
        return new IncomeResponse(
                i.getId(),
                i.getAccount().getId(),
                i.getAccount().getName(),
                i.getCategory().getId(),
                name,
                i.getCategory().isSystem(),
                i.getCategory().getType(),
                color,
                i.getAmount(),
                i.getComment(),
                i.getDate(),
                i.getCreatedAt()
        );
    }

    public static IncomeResponse from(Income i) {
        return from(i, null);
    }
}
