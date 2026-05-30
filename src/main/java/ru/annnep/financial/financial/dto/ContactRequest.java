package ru.annnep.financial.financial.dto;

import lombok.Data;

@Data
public class ContactRequest {
    private String firstName;
    private String lastName;
    private String phone;
    private String email;
}
