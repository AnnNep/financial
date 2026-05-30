package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class TransactionFiltersResponse {
    private List<CategoryResponse> categories;
    private TransferFilterOption   transfers;
}
