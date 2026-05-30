package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDate;

@Data
@AllArgsConstructor
public class DateRangeResponse {
    private LocalDate firstDate;
    private LocalDate lastDate;
}
