package ru.annnep.financial.financial.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.annnep.financial.financial.entity.UserAvatar;
import ru.annnep.financial.financial.service.AvatarService;

@Tag(name = "Avatar", description = "Управление аватаром пользователя")
@RestController
@RequestMapping("/api/users/{userId}/avatar")
@RequiredArgsConstructor
public class AvatarController {

    private final AvatarService avatarService;

    @Operation(
            summary = "Загрузить / заменить аватар",
            description = "Загружает аватар для указанного пользователя. " +
                    "Допустимые форматы: JPEG, PNG, GIF, WebP, BMP, TIFF, HEIC. Максимум 100 МБ. " +
                    "Если аватар уже существует — он заменяется.",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "200", description = "Аватар успешно загружен"),
                    @ApiResponse(responseCode = "400", description = "Недопустимый формат или размер файла", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Пользователь не найден", content = @Content)
            }
    )
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> upload(
            @Parameter(description = "ID пользователя") @PathVariable Long userId,
            @RequestPart("avatar") MultipartFile avatar) {
        avatarService.upload(userId, avatar);
        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "Получить аватар",
            description = "Возвращает бинарные данные аватара с оригинальным Content-Type. " +
                    "Эндпоинт публичный — авторизация не требуется.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Изображение аватара",
                            content = @Content(mediaType = "image/*")),
                    @ApiResponse(responseCode = "404", description = "Аватар не найден", content = @Content)
            }
    )
    @GetMapping
    public ResponseEntity<byte[]> get(
            @Parameter(description = "ID пользователя") @PathVariable Long userId) {
        UserAvatar avatar = avatarService.get(userId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, avatar.getContentType())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + avatar.getFilename() + "\"")
                .body(avatar.getData());
    }

    @Operation(
            summary = "Удалить аватар",
            description = "Удаляет аватар пользователя.",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "204", description = "Аватар удалён"),
                    @ApiResponse(responseCode = "401", description = "Требуется авторизация", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Аватар не найден", content = @Content)
            }
    )
    @DeleteMapping
    public ResponseEntity<Void> delete(
            @Parameter(description = "ID пользователя") @PathVariable Long userId) {
        avatarService.delete(userId);
        return ResponseEntity.noContent().build();
    }
}
