package ru.annnep.financial.financial.service;

import ru.annnep.financial.financial.dto.UpdateProfileRequest;
import ru.annnep.financial.financial.entity.User;

import java.util.List;

public interface UserService {

    User getById(Long id);

    List<User> getAll();

    User create(User user);

    User update(Long id, User user);

    User updateProfile(Long id, UpdateProfileRequest request);

    void delete(Long id);

    void setEnabled(Long id, boolean enabled);

    List<User> search(String query);
}
