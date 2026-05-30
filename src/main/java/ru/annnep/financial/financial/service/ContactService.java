package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.annnep.financial.financial.dto.ContactRequest;
import ru.annnep.financial.financial.dto.ContactResponse;
import ru.annnep.financial.financial.entity.Contact;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.repository.ContactRepository;

import java.util.List;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ContactService {

    private final ContactRepository contactRepository;

    public List<ContactResponse> getAll(User owner, String firstName, String lastName) {
        return contactRepository
                .findAllByOwnerIdOrderByCreatedAtDesc(owner.getId())
                .stream()
                .filter(c -> firstName == null || matchesIgnoreCase(c.getFirstName(), firstName))
                .filter(c -> lastName  == null || matchesIgnoreCase(c.getLastName(),  lastName))
                .map(ContactResponse::from)
                .toList();
    }

    private boolean matchesIgnoreCase(String value, String query) {
        return value != null && value.toLowerCase().contains(query.toLowerCase());
    }

    public ContactResponse getById(User owner, Long contactId) {
        return ContactResponse.from(findOwned(owner, contactId));
    }

    @Transactional
    public ContactResponse create(User owner, ContactRequest request) {
        Contact contact = Contact.builder()
                .owner(owner)
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .phone(request.getPhone())
                .email(request.getEmail())
                .favorite(false)
                .build();
        return ContactResponse.from(contactRepository.save(contact));
    }

    @Transactional
    public ContactResponse update(User owner, Long contactId, ContactRequest request) {
        Contact contact = findOwned(owner, contactId);
        contact.setFirstName(request.getFirstName());
        contact.setLastName(request.getLastName());
        contact.setPhone(request.getPhone());
        contact.setEmail(request.getEmail());
        return ContactResponse.from(contactRepository.save(contact));
    }

    @Transactional
    public void delete(User owner, Long contactId) {
        Contact contact = findOwned(owner, contactId);
        contactRepository.delete(contact);
    }

    @Transactional
    public ContactResponse setFavorite(User owner, Long contactId, boolean favorite) {
        Contact contact = findOwned(owner, contactId);
        contact.setFavorite(favorite);
        return ContactResponse.from(contactRepository.save(contact));
    }

    private Contact findOwned(User owner, Long contactId) {
        return contactRepository.findByIdAndOwnerId(contactId, owner.getId())
                .orElseThrow(() -> new NoSuchElementException("Contact not found: " + contactId));
    }
}
