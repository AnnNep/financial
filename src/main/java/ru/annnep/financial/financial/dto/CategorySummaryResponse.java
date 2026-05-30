package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import ru.annnep.financial.financial.entity.CategoryType;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class CategorySummaryResponse {
    private Long categoryId;
    private String categoryName;
    private String categoryColor;
    private CategoryType categoryType;
    private BigDecimal totalAmount;
    private long transactionCount;
}
