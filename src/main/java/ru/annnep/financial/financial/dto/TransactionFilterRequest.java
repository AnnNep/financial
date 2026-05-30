package ru.annnep.financial.financial.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class TransactionFilterRequest {
    private Long accountId;
    private List<Long> categoryIds;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateFrom;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateTo;
    private BigDecimal amountFrom;
    private BigDecimal amountTo;
}
