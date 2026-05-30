package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import ru.annnep.financial.financial.entity.Account;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class AccountResponse {
    private Long id;
    private String name;
    private BigDecimal balance;
    private LocalDateTime createdAt;

    public static AccountResponse from(Account a) {
        return new AccountResponse(a.getId(), a.getName(), a.getBalance(), a.getCreatedAt());
    }
}
