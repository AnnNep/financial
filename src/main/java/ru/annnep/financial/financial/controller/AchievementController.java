package ru.annnep.financial.financial.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.annnep.financial.financial.dto.AchievementRequest;
import ru.annnep.financial.financial.dto.AchievementResponse;
import ru.annnep.financial.financial.dto.UserAchievementResponse;
import ru.annnep.financial.financial.entity.Achievement;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.service.AchievementService;

import java.util.List;

@Tag(name = "Achievements", description = "Достижения пользователей")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
public class AchievementController {

    private final AchievementService achievementService;

    // ── achievement catalog ───────────────────────────────────────────────────

    @Operation(summary = "Список всех достижений")
    @GetMapping("/api/achievements")
    public List<AchievementResponse> getAll() {
        return achievementService.getAll();
    }

    @Operation(summary = "Получить достижение по ID")
    @GetMapping("/api/achievements/{id}")
    public AchievementResponse getById(@PathVariable Long id) {
        return achievementService.getById(id);
    }

    @Operation(summary = "Получить изображение достижения",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Изображение",
                            content = @Content(mediaType = "image/*")),
                    @ApiResponse(responseCode = "404", description = "Изображение не задано", content = @Content)
            })
    @GetMapping("/api/achievements/{id}/image")
    public ResponseEntity<byte[]> getImage(@PathVariable Long id) {
        Achievement a = achievementService.getImageData(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, a.getImageContentType())
                .body(a.getImageData());
    }

    @Operation(summary = "Создать достижение (admin)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/api/achievements")
    public ResponseEntity<AchievementResponse> create(@RequestBody AchievementRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(achievementService.create(request));
    }

    @Operation(summary = "Обновить достижение (admin)")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/api/achievements/{id}")
    public AchievementResponse update(@PathVariable Long id, @RequestBody AchievementRequest request) {
        return achievementService.update(id, request);
    }

    @Operation(summary = "Удалить достижение (admin)")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/api/achievements/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        achievementService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Загрузить изображение для достижения (admin)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping(value = "/api/achievements/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> uploadImage(@PathVariable Long id,
                                            @RequestPart("image") MultipartFile image) {
        achievementService.uploadImage(id, image);
        return ResponseEntity.ok().build();
    }

    // ── user achievements ─────────────────────────────────────────────────────

    @Operation(summary = "Список достижений пользователя (видно всем авторизованным)")
    @GetMapping("/api/users/{userId}/achievements")
    public List<UserAchievementResponse> getUserAchievements(@PathVariable Long userId) {
        return achievementService.getUserAchievements(userId);
    }

    @Operation(summary = "Присвоить достижение пользователю (admin)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/api/users/{userId}/achievements/{achievementId}")
    public ResponseEntity<UserAchievementResponse> grantToUser(@PathVariable Long userId,
                                                                @PathVariable Long achievementId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(achievementService.grantToUser(userId, achievementId));
    }

    @Operation(summary = "Отозвать достижение у пользователя (admin)")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/api/users/{userId}/achievements/{achievementId}")
    public ResponseEntity<Void> revokeFromUser(@PathVariable Long userId,
                                                @PathVariable Long achievementId) {
        achievementService.revokeFromUser(userId, achievementId);
        return ResponseEntity.noContent().build();
    }
}
