package ru.annnep.financial.financial.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import ru.annnep.financial.financial.dto.NotificationResponse;
import ru.annnep.financial.financial.dto.StreakResponse;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class SseEmitterService {

    private static final long TIMEOUT = 30 * 60 * 1000L; // 30 minutes

    private final ConcurrentHashMap<Long, SseEmitter> emitters = new ConcurrentHashMap<>();

    public SseEmitter createEmitter(Long userId) {
        SseEmitter old = emitters.get(userId);
        if (old != null) {
            old.complete();
        }

        SseEmitter emitter = new SseEmitter(TIMEOUT);
        emitter.onCompletion(() -> emitters.remove(userId, emitter));
        emitter.onTimeout(() -> emitters.remove(userId, emitter));
        emitter.onError(e -> emitters.remove(userId, emitter));
        emitters.put(userId, emitter);
        log.info("SSE: created emitter for user {}, total emitters: {}", userId, emitters.size());

        // Отправляем heartbeat, чтобы flush HTTP response —
        // OkHttp EventSource не вызывает onOpen пока не получит данные.
        try {
            emitter.send(SseEmitter.event().comment("connected"));
        } catch (IOException e) {
            log.debug("SSE heartbeat failed for user {}: {}", userId, e.getMessage());
        }

        return emitter;
    }

    public void sendToUser(Long userId, NotificationResponse notification) {
        SseEmitter emitter = emitters.get(userId);
        if (emitter == null) {
            return;
        }
        try {
            emitter.send(SseEmitter.event()
                    .name("notification")
                    .data(notification));
        } catch (IOException e) {
            log.debug("SSE send failed for user {}: {}", userId, e.getMessage());
            emitters.remove(userId, emitter);
        }
    }

    public void sendStreakUpdate(Long userId, StreakResponse streak) {
        SseEmitter emitter = emitters.get(userId);
        if (emitter == null) {
            log.warn("SSE streak: no emitter for user {}, active emitters: {}", userId, emitters.keySet());
            return;
        }
        try {
            log.info("SSE streak: sending streak_update to user {}, streak={}", userId, streak.getCurrentStreak());
            emitter.send(SseEmitter.event()
                    .name("streak_update")
                    .data(streak));
        } catch (IOException e) {
            log.warn("SSE streak send failed for user {}: {}", userId, e.getMessage());
            emitters.remove(userId, emitter);
        }
    }

    public void removeEmitter(Long userId) {
        emitters.remove(userId);
    }
}
