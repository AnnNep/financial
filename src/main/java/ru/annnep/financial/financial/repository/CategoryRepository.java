package ru.annnep.financial.financial.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.entity.CategoryType;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    /** Системные категории + собственные категории пользователя */
    @Query("""
            SELECT c FROM Category c
            WHERE c.system = TRUE
               OR (c.system = FALSE AND c.owner.id = :ownerId)
            ORDER BY c.system DESC, c.name ASC
            """)
    List<Category> findAllAccessible(Long ownerId);

    /** Системные категории + собственные категории пользователя, фильтрованные по типу */
    @Query("""
            SELECT c FROM Category c
            WHERE (c.system = TRUE OR (c.system = FALSE AND c.owner.id = :ownerId))
              AND c.type = :type
            ORDER BY c.system DESC, c.name ASC
            """)
    List<Category> findAllAccessibleByType(Long ownerId, CategoryType type);

    /** Доступ к конкретной категории: системная или принадлежит пользователю */
    @Query("""
            SELECT c FROM Category c
            WHERE c.id = :id
              AND (c.system = TRUE OR c.owner.id = :ownerId)
            """)
    Optional<Category> findAccessibleById(Long id, Long ownerId);

    /** Только пользовательская категория — для изменения / удаления */
    Optional<Category> findByIdAndOwnerId(Long id, Long ownerId);

    @Query("SELECT COUNT(c) FROM Category c WHERE c.owner.id = :ownerId AND c.system = FALSE")
    long countUserCategoriesByOwnerId(Long ownerId);

    Optional<Category> findByNameAndSystemTrueAndType(String name, CategoryType type);
}
