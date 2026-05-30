package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import ru.annnep.financial.financial.entity.Transfer;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class TransferResponse {
    private Long id;
    private Long fromAccountId;
    private String fromAccountName;
    private Long toAccountId;
    private String toAccountName;
    private BigDecimal amount;
    private String comment;
    private LocalDateTime date;
    private LocalDateTime createdAt;

    public static TransferResponse from(Transfer t) {
        return new TransferResponse(
                t.getId(),
                t.getFromAccount().getId(),
                t.getFromAccount().getName(),
                t.getToAccount().getId(),
                t.getToAccount().getName(),
                t.getAmount(),
                t.getComment(),
                t.getDate(),
                t.getCreatedAt()
        );
    }
}
