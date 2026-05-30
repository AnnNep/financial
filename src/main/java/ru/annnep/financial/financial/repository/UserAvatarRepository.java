package ru.annnep.financial.financial.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.annnep.financial.financial.entity.UserAvatar;

public interface UserAvatarRepository extends JpaRepository<UserAvatar, Long> {
}
