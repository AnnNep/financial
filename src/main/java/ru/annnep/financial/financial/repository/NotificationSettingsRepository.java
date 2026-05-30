package ru.annnep.financial.financial.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.annnep.financial.financial.entity.NotificationSettings;

import java.util.Optional;

public interface NotificationSettingsRepository extends JpaRepository<NotificationSettings, Long> {

    Optional<NotificationSettings> findByUserId(Long userId);
}
