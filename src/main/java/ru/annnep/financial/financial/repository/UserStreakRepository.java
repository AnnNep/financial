package ru.annnep.financial.financial.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.annnep.financial.financial.entity.UserStreak;

public interface UserStreakRepository extends JpaRepository<UserStreak, Long> {
}
