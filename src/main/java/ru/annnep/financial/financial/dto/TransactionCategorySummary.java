package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class TransactionCategorySummary {
    private List<CategorySummaryResponse> expenses;
    private List<CategorySummaryResponse> incomes;
}
