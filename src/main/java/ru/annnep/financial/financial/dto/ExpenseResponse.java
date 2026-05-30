package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.entity.Expense;
import ru.annnep.financial.financial.entity.UserCategoryOverride;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class ExpenseResponse {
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

    public static ExpenseResponse from(Expense e, UserCategoryOverride override) {
        String name  = e.getCategory().getName();
        String color = e.getCategory().getColor();
        if (override != null) {
            if (override.getName()  != null) name  = override.getName();
            if (override.getColor() != null) color = override.getColor();
        }
        return new ExpenseResponse(
                e.getId(),
                e.getAccount().getId(),
                e.getAccount().getName(),
                e.getCategory().getId(),
                name,
                e.getCategory().isSystem(),
                e.getCategory().getType(),
                color,
                e.getAmount(),
                e.getComment(),
                e.getDate(),
                e.getCreatedAt()
        );
    }

    public static ExpenseResponse from(Expense e) {
        return from(e, null);
    }
}
