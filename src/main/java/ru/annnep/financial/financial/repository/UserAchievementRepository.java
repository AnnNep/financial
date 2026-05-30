package ru.annnep.financial.financial.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.annnep.financial.financial.entity.UserAchievement;

import java.util.List;
import java.util.Optional;

public interface UserAchievementRepository extends JpaRepository<UserAchievement, Long> {

    @Query("SELECT ua FROM UserAchievement ua JOIN FETCH ua.achievement WHERE ua.user.id = :userId ORDER BY ua.grantedAt DESC")
    List<UserAchievement> findAllByUserId(Long userId);

    boolean existsByUserIdAndAchievementId(Long userId, Long achievementId);

    Optional<UserAchievement> findByUserIdAndAchievementId(Long userId, Long achievementId);
}
