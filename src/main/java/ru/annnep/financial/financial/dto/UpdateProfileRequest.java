package ru.annnep.financial.financial.dto;

import lombok.Data;

@Data
public class UpdateProfileRequest {
    private String email;
    private String firstName;
    private String lastName;
}
