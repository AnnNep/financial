package ru.annnep.financial.financial.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.annnep.financial.financial.entity.Contact;

import java.util.List;
import java.util.Optional;

public interface ContactRepository extends JpaRepository<Contact, Long> {

    @Query("SELECT c FROM Contact c WHERE c.owner.id = :ownerId ORDER BY c.createdAt DESC")
    List<Contact> findAllByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    Optional<Contact> findByIdAndOwnerId(Long id, Long ownerId);
}
