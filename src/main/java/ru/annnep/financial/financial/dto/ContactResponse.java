package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import ru.annnep.financial.financial.entity.Contact;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class ContactResponse {
    private Long id;
    private String firstName;
    private String lastName;
    private String phone;
    private String email;
    private boolean favorite;
    private LocalDateTime createdAt;

    public static ContactResponse from(Contact c) {
        return new ContactResponse(
                c.getId(),
                c.getFirstName(),
                c.getLastName(),
                c.getPhone(),
                c.getEmail(),
                c.isFavorite(),
                c.getCreatedAt()
        );
    }
}
