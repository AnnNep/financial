package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import ru.annnep.financial.financial.entity.User;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class UserProfileResponse {
    private Long id;
    private String username;
    private String email;
    private String firstName;
    private String lastName;
    private LocalDateTime createdAt;
    private boolean hasAvatar;
    private boolean isFriend;

    public static UserProfileResponse from(User u, boolean hasAvatar) {
        return new UserProfileResponse(
                u.getId(),
                u.getUsername(),
                u.getEmail(),
                u.getFirstName(),
                u.getLastName(),
                u.getCreatedAt(),
                hasAvatar,
                false
        );
    }

    public static UserProfileResponse from(User u, boolean hasAvatar, boolean isFriend) {
        return new UserProfileResponse(
                u.getId(),
                u.getUsername(),
                u.getEmail(),
                u.getFirstName(),
                u.getLastName(),
                u.getCreatedAt(),
                hasAvatar,
                isFriend
        );
    }
}
