package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.annnep.financial.financial.entity.UserAvatar;
import ru.annnep.financial.financial.repository.UserAvatarRepository;
import ru.annnep.financial.financial.repository.UserRepository;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.NoSuchElementException;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AvatarService {

    private static final long MAX_SIZE_BYTES = 100L * 1024 * 1024;
    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp",
            "image/bmp", "image/tiff", "image/heic", "image/heif"
    );

    private final UserAvatarRepository avatarRepository;
    private final UserRepository userRepository;

    @Transactional
    public UserAvatar upload(Long userId, MultipartFile file) {
        if (!userRepository.existsById(userId)) {
            throw new NoSuchElementException("User not found: " + userId);
        }
        validate(file);
        try {
            UserAvatar avatar = UserAvatar.builder()
                    .userId(userId)
                    .data(file.getBytes())
                    .contentType(file.getContentType())
                    .filename(file.getOriginalFilename())
                    .fileSize(file.getSize())
                    .uploadedAt(LocalDateTime.now())
                    .build();
            return avatarRepository.save(avatar);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read uploaded file", e);
        }
    }

    @Transactional(readOnly = true)
    public UserAvatar get(Long userId) {
        return avatarRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("Avatar not found for user: " + userId));
    }

    @Transactional(readOnly = true)
    public boolean exists(Long userId) {
        return avatarRepository.existsById(userId);
    }

    @Transactional
    public void delete(Long userId) {
        if (!avatarRepository.existsById(userId)) {
            throw new NoSuchElementException("Avatar not found for user: " + userId);
        }
        avatarRepository.deleteById(userId);
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File must not be empty");
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new IllegalArgumentException("File size exceeds the 100 MB limit");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new IllegalArgumentException(
                    "Unsupported image type: " + contentType + ". Allowed: " + ALLOWED_TYPES);
        }
    }
}
