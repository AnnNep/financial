package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.annnep.financial.financial.dto.AchievementRequest;
import ru.annnep.financial.financial.dto.AchievementResponse;
import ru.annnep.financial.financial.dto.UserAchievementResponse;
import ru.annnep.financial.financial.entity.Achievement;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.entity.UserAchievement;
import ru.annnep.financial.financial.repository.AchievementRepository;
import ru.annnep.financial.financial.repository.UserAchievementRepository;
import ru.annnep.financial.financial.repository.UserRepository;

import java.io.IOException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AchievementService {

    private static final long   MAX_IMAGE_BYTES = 100L * 1024 * 1024;
    private static final Set<String> ALLOWED_TYPES = Set.of(
            MediaType.IMAGE_JPEG_VALUE, MediaType.IMAGE_PNG_VALUE, MediaType.IMAGE_GIF_VALUE,
            "image/webp", "image/bmp", "image/tiff", "image/heic", "image/heif"
    );

    private final AchievementRepository     achievementRepository;
    private final UserAchievementRepository userAchievementRepository;
    private final UserRepository            userRepository;

    public List<AchievementResponse> getAll() {
        return achievementRepository.findAll().stream()
                .map(AchievementResponse::from)
                .toList();
    }

    public AchievementResponse getById(Long id) {
        return AchievementResponse.from(findAchievement(id));
    }

    public Achievement getImageData(Long id) {
        Achievement achievement = findAchievement(id);
        if (achievement.getImageData() == null || achievement.getImageData().length == 0) {
            throw new NoSuchElementException("Image not found for achievement: " + id);
        }
        return achievement;
    }

    @Transactional
    public AchievementResponse create(AchievementRequest request) {
        validateRequest(request);
        Achievement achievement = Achievement.builder()
                .name(request.getName().strip())
                .description(request.getDescription().strip())
                .build();
        return AchievementResponse.from(achievementRepository.save(achievement));
    }

    @Transactional
    public AchievementResponse update(Long id, AchievementRequest request) {
        validateRequest(request);
        Achievement achievement = findAchievement(id);
        achievement.setName(request.getName().strip());
        achievement.setDescription(request.getDescription().strip());
        return AchievementResponse.from(achievementRepository.save(achievement));
    }

    @Transactional
    public void delete(Long id) {
        achievementRepository.delete(findAchievement(id));
    }

    @Transactional
    public void uploadImage(Long id, MultipartFile file) {
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("Unsupported image type: " + contentType);
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("Image exceeds 100 MB limit");
        }
        Achievement achievement = findAchievement(id);
        try {
            achievement.setImageData(file.getBytes());
            achievement.setImageContentType(contentType);
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to read image data", e);
        }
        achievementRepository.save(achievement);
    }

    // ── user achievements ─────────────────────────────────────────────────────

    public List<UserAchievementResponse> getUserAchievements(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new NoSuchElementException("User not found: " + userId);
        }
        return userAchievementRepository.findAllByUserId(userId).stream()
                .map(UserAchievementResponse::from)
                .toList();
    }

    @Transactional
    public UserAchievementResponse grantToUser(Long userId, Long achievementId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));
        Achievement achievement = findAchievement(achievementId);
        if (userAchievementRepository.existsByUserIdAndAchievementId(userId, achievementId)) {
            throw new IllegalStateException("User already has achievement: " + achievementId);
        }
        UserAchievement ua = UserAchievement.builder()
                .user(user)
                .achievement(achievement)
                .build();
        return UserAchievementResponse.from(userAchievementRepository.save(ua));
    }

    @Transactional
    public void revokeFromUser(Long userId, Long achievementId) {
        UserAchievement ua = userAchievementRepository
                .findByUserIdAndAchievementId(userId, achievementId)
                .orElseThrow(() -> new NoSuchElementException("Achievement not granted to user"));
        userAchievementRepository.delete(ua);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private Achievement findAchievement(Long id) {
        return achievementRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Achievement not found: " + id));
    }

    private void validateRequest(AchievementRequest request) {
        if (request.getName() == null || request.getName().isBlank()) {
            throw new IllegalArgumentException("Achievement name must not be blank");
        }
        if (request.getDescription() == null || request.getDescription().isBlank()) {
            throw new IllegalArgumentException("Achievement description must not be blank");
        }
    }
}
