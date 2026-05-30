package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import ru.annnep.financial.financial.entity.Friendship;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class FriendResponse {
    private Long friendshipId;
    private Long userId;
    private String username;
    private String firstName;
    private String lastName;
    private boolean favorite;
    private LocalDateTime addedAt;

    public static FriendResponse from(Friendship f) {
        return new FriendResponse(
                f.getId(),
                f.getFriend().getId(),
                f.getFriend().getUsername(),
                f.getFriend().getFirstName(),
                f.getFriend().getLastName(),
                f.isFavorite(),
                f.getCreatedAt()
        );
    }
}
