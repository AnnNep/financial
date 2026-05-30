package ru.annnep.financial.financial.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.annnep.financial.financial.entity.UserCategoryOverride;

import java.util.List;
import java.util.Optional;

public interface UserCategoryOverrideRepository extends JpaRepository<UserCategoryOverride, Long> {

    List<UserCategoryOverride> findAllByUserId(Long userId);

    Optional<UserCategoryOverride> findByUserIdAndCategoryId(Long userId, Long categoryId);
}
