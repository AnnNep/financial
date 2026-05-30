package ru.annnep.financial.financial.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.annnep.financial.financial.entity.Notification;

import java.time.LocalDateTime;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<Notification> findByUserIdAndCreatedAtAfterOrderByCreatedAtDesc(Long userId,
                                                                         LocalDateTime since,
                                                                         Pageable pageable);

    long countByUserIdAndReadFalse(Long userId);

    Optional<Notification> findByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("UPDATE Notification n SET n.read = true WHERE n.user.id = :userId AND n.read = false")
    int markAllAsRead(@Param("userId") Long userId);

    long countByUserIdAndSeenFalse(Long userId);

    @Modifying
    @Query("UPDATE Notification n SET n.seen = true WHERE n.user.id = :userId AND n.seen = false")
    int markAllAsSeen(@Param("userId") Long userId);

    @Modifying
    @Query("UPDATE Notification n SET n.read = true WHERE n.id IN :ids AND n.user.id = :userId AND n.read = false")
    int markAsReadBatch(@Param("userId") Long userId, @Param("ids") java.util.List<Long> ids);
}
