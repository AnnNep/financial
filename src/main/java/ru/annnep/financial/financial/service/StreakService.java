package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.annnep.financial.financial.dto.FriendStreakResponse;
import ru.annnep.financial.financial.dto.StreakResponse;
import ru.annnep.financial.financial.entity.Friendship;
import ru.annnep.financial.financial.entity.NotificationType;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.entity.UserStreak;
import ru.annnep.financial.financial.repository.FriendshipRepository;
import ru.annnep.financial.financial.repository.UserRepository;
import ru.annnep.financial.financial.repository.UserStreakRepository;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StreakService {

    private final UserStreakRepository    streakRepository;
    private final UserRepository          userRepository;
    private final FriendshipRepository    friendshipRepository;
    private final AchievementGrantService achievementGrantService;
    private final NotificationService     notificationService;
    private final SseEmitterService       sseEmitterService;

    /**
     * Записывает активность пользователя за сегодня.
     * Страйк обнуляется, если с последней операции прошло более 3 дней.
     * Повторные вызовы в один и тот же день не изменяют счётчик.
     */
    @Transactional
    public void recordActivity(User user) {
        LocalDate today = LocalDate.now();

        UserStreak streak = streakRepository.findById(user.getId())
                .orElseGet(() -> UserStreak.builder()
                        .userId(user.getId())
                        .currentStreak(0)
                        .streakResetCount(0)
                        .build());

        // Сегодня уже засчитано — ничего не делаем
        if (today.equals(streak.getLastActivityDate())) {
            return;
        }

        if (streak.getLastActivityDate() == null) {
            streak.setCurrentStreak(1);
        } else {
            long daysSince = ChronoUnit.DAYS.between(streak.getLastActivityDate(), today);
            if (daysSince > 3) {
                // Страйк сгорел
                streak.setStreakResetCount(streak.getStreakResetCount() + 1);
                streak.setCurrentStreak(1);
            } else {
                // Продолжаем страйк (в т.ч. при пропуске до 2 дней включительно)
                streak.setCurrentStreak(streak.getCurrentStreak() + 1);
            }
        }

        streak.setLastActivityDate(today);
        UserStreak saved = streakRepository.save(streak);

        // Push streak update via SSE (real-time badge refresh)
        try {
            sseEmitterService.sendStreakUpdate(user.getId(), StreakResponse.from(saved));
        } catch (Exception e) {
            // SSE failure is non-critical
        }

        int current = saved.getCurrentStreak();
        if (current == 7 || current == 14 || current == 30 || current == 60 || current == 90) {
            notificationService.createNotification(
                    user,
                    NotificationType.STREAK_MILESTONE,
                    current + " активных дней!",
                    "Поздравляем! Вы вели учёт финансов уже " + current + " дней!",
                    "{\"activeDays\":" + current + "}"
            );
        }

        achievementGrantService.checkAfterStreak(user, saved);
    }

    public StreakResponse getStreak(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new NoSuchElementException("User not found: " + userId);
        }
        return streakRepository.findById(userId)
                .map(StreakResponse::from)
                .orElseGet(() -> StreakResponse.empty(userId));
    }

    public List<FriendStreakResponse> getFriendsStreaks(Long ownerId) {
        List<Friendship> friendships = friendshipRepository.findAllByOwnerIdOrderByCreatedAtDesc(ownerId);

        List<Long> friendIds = friendships.stream()
                .map(f -> f.getFriend().getId())
                .toList();

        Map<Long, UserStreak> streakMap = streakRepository.findAllById(friendIds).stream()
                .collect(Collectors.toMap(UserStreak::getUserId, Function.identity()));

        return friendships.stream()
                .map(f -> {
                    User friend = f.getFriend();
                    UserStreak streak = streakMap.get(friend.getId());
                    int currentStreak = streak != null ? streak.getCurrentStreak() : 0;
                    LocalDate lastActivity = streak != null ? streak.getLastActivityDate() : null;
                    return new FriendStreakResponse(
                            friend.getId(),
                            friend.getUsername(),
                            friend.getFirstName(),
                            friend.getLastName(),
                            currentStreak,
                            lastActivity
                    );
                })
                .toList();
    }
}
