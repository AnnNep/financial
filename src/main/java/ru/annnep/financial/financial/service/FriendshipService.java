package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.annnep.financial.financial.dto.AddFriendRequest;
import ru.annnep.financial.financial.dto.FriendResponse;
import ru.annnep.financial.financial.entity.Friendship;
import ru.annnep.financial.financial.entity.NotificationType;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.repository.FriendshipRepository;
import ru.annnep.financial.financial.repository.UserRepository;

import java.util.List;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FriendshipService {

    private final FriendshipRepository friendshipRepository;
    private final UserRepository userRepository;
    private final AchievementGrantService achievementGrantService;
    private final NotificationService notificationService;

    public List<FriendResponse> getAll(User owner) {
        return friendshipRepository
                .findAllByOwnerIdOrderByCreatedAtDesc(owner.getId())
                .stream()
                .map(FriendResponse::from)
                .toList();
    }

    public FriendResponse getById(User owner, Long friendshipId) {
        return FriendResponse.from(findOwned(owner, friendshipId));
    }

    @Transactional
    public FriendResponse add(User owner, AddFriendRequest request) {
        Long friendId = request.getUserId();

        if (owner.getId().equals(friendId)) {
            throw new IllegalArgumentException("Cannot add yourself as a friend");
        }
        User friendUser = userRepository.findById(friendId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + friendId));
        if (friendshipRepository.existsByOwnerIdAndFriendId(owner.getId(), friendId)) {
            throw new IllegalStateException("Already friends with user: " + friendId);
        }

        Friendship friendship = Friendship.builder()
                .owner(owner)
                .friend(friendUser)
                .favorite(false)
                .build();
        FriendResponse response = FriendResponse.from(friendshipRepository.save(friendship));
        notificationService.createNotification(
                friendUser,
                NotificationType.FRIEND_REQUEST,
                "Новый друг!",
                owner.getFirstName() + " " + owner.getLastName() + " добавил(а) вас в друзья",
                "{\"friendId\":" + owner.getId() + "}"
        );
        achievementGrantService.checkAfterFriendship(owner);
        return response;
    }

    @Transactional
    public void delete(User owner, Long friendshipId) {
        Friendship friendship = findOwned(owner, friendshipId);
        friendshipRepository.delete(friendship);
    }

    @Transactional
    public FriendResponse setFavorite(User owner, Long friendshipId, boolean favorite) {
        Friendship friendship = findOwned(owner, friendshipId);
        friendship.setFavorite(favorite);
        return FriendResponse.from(friendshipRepository.save(friendship));
    }

    private Friendship findOwned(User owner, Long friendshipId) {
        return friendshipRepository.findByIdAndOwnerId(friendshipId, owner.getId())
                .orElseThrow(() -> new NoSuchElementException("Friend not found: " + friendshipId));
    }
}
