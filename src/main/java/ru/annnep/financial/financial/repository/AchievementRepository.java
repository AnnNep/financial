package ru.annnep.financial.financial.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.annnep.financial.financial.entity.Achievement;

import java.util.Optional;

public interface AchievementRepository extends JpaRepository<Achievement, Long> {
    Optional<Achievement> findByName(String name);
}
