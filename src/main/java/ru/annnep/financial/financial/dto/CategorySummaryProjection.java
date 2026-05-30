package ru.annnep.financial.financial.dto;

import java.math.BigDecimal;

/**
 * Spring Data JPA projection interface for native GROUP BY queries.
 * Column aliases in SQL must match getter names (case-insensitive).
 * Example: "SUM(e.amount) AS totalAmount" → getTotalAmount()
 */
public interface CategorySummaryProjection {
    Long getCategoryId();
    String getCategoryName();
    String getCategoryColor();
    /** Returned as String because native SQL returns VARCHAR; service converts to CategoryType enum. */
    String getCategoryType();
    BigDecimal getTotalAmount();
    long getTransactionCount();
}
