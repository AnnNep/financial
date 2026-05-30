package ru.annnep.financial.financial.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.annnep.financial.financial.entity.Friendship;

import java.util.List;
import java.util.Optional;

public interface FriendshipRepository extends JpaRepository<Friendship, Long> {

    @Query("SELECT f FROM Friendship f JOIN FETCH f.friend WHERE f.owner.id = :ownerId ORDER BY f.createdAt DESC")
    List<Friendship> findAllByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    Optional<Friendship> findByIdAndOwnerId(Long id, Long ownerId);

    boolean existsByOwnerIdAndFriendId(Long ownerId, Long friendId);

    long countByOwnerId(Long ownerId);
}
