package ru.annnep.financial.financial.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ru.annnep.financial.financial.dto.*;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.service.QaService;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

@Tag(name = "QA", description = "Быстрое создание тестовых данных (только при qa.enabled=true)")
@RestController
@RequestMapping("/qa")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "qa.enabled", havingValue = "true")
public class QaController {

    private final QaService qaService;

    // ── Users ─────────────────────────────────────────────────────────────────

    @Operation(summary = "Регистрация пользователя с указанными credentials")
    @PostMapping("/register")
    public QaUserResponse register(@RequestBody Map<String, String> body) {
        return qaService.registerUser(
                body.getOrDefault("username", "qa_user"),
                body.getOrDefault("password", "QaPass1234"),
                body.get("firstName"),
                body.get("lastName"));
    }

    @Operation(summary = "Регистрация случайного пользователя (Faker)")
    @PostMapping("/register/random")
    public QaUserResponse registerRandom() {
        return qaService.registerRandomUser();
    }

    @Operation(summary = "Регистрация N случайных пользователей")
    @PostMapping("/register/random/batch")
    public List<QaUserResponse> registerRandomBatch(@RequestParam(defaultValue = "5") int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> qaService.registerRandomUser())
                .toList();
    }

    // ── Financial seed (requires JWT) ─────────────────────────────────────────

    @Operation(summary = "Создать N счетов с рандомными балансами")
    @PostMapping("/seed/accounts")
    public Map<String, Object> seedAccounts(@AuthenticationPrincipal User user,
                                            @RequestParam(defaultValue = "3") int count) {
        List<Long> ids = qaService.seedAccounts(user, count);
        return Map.of("accountIds", ids, "count", ids.size());
    }

    @Operation(summary = "Создать N расходов за последние 3 месяца")
    @PostMapping("/seed/expenses")
    public Map<String, Object> seedExpenses(@AuthenticationPrincipal User user,
                                            @RequestParam(defaultValue = "30") int count) {
        return Map.of("created", qaService.seedExpenses(user, count));
    }

    @Operation(summary = "Создать N доходов за последние 3 месяца")
    @PostMapping("/seed/incomes")
    public Map<String, Object> seedIncomes(@AuthenticationPrincipal User user,
                                           @RequestParam(defaultValue = "15") int count) {
        return Map.of("created", qaService.seedIncomes(user, count));
    }

    @Operation(summary = "Создать N переводов между счетами")
    @PostMapping("/seed/transfers")
    public Map<String, Object> seedTransfers(@AuthenticationPrincipal User user,
                                             @RequestParam(defaultValue = "5") int count) {
        return Map.of("created", qaService.seedTransfers(user, count));
    }

    @Operation(summary = "Создать пользовательские категории")
    @PostMapping("/seed/categories")
    public Map<String, Object> seedCategories(@AuthenticationPrincipal User user,
                                              @RequestParam(defaultValue = "3") int expenseCount,
                                              @RequestParam(defaultValue = "2") int incomeCount) {
        List<Long> ids = qaService.seedCategories(user, expenseCount, incomeCount);
        return Map.of("categoryIds", ids, "count", ids.size());
    }

    // ── Social seed (requires JWT) ────────────────────────────────────────────

    @Operation(summary = "Добавить друзей по списку userId")
    @PostMapping("/seed/friends")
    public Map<String, Object> seedFriends(@AuthenticationPrincipal User user,
                                           @RequestBody Map<String, List<Long>> body) {
        List<Long> userIds = body.getOrDefault("userIds", List.of());
        return Map.of("created", qaService.seedFriends(user, userIds));
    }

    @Operation(summary = "Создать N случайных контактов")
    @PostMapping("/seed/contacts")
    public Map<String, Object> seedContacts(@AuthenticationPrincipal User user,
                                            @RequestParam(defaultValue = "10") int count) {
        return Map.of("created", qaService.seedContacts(user, count));
    }

    // ── Notifications ─────────────────────────────────────────────────────────

    @Operation(summary = "Отправить одно уведомление (+ SSE push)")
    @PostMapping("/notifications/send")
    public NotificationResponse sendNotification(@AuthenticationPrincipal User user,
                                                  @RequestBody QaNotificationRequest request) {
        return qaService.sendNotification(user, request.getType(),
                request.getTitle(), request.getBody(), request.getPayload());
    }

    @Operation(summary = "Создать N случайных уведомлений разных типов")
    @PostMapping("/notifications/seed")
    public Map<String, Object> seedNotifications(@AuthenticationPrincipal User user,
                                                  @RequestParam(defaultValue = "10") int count) {
        return Map.of("created", qaService.seedNotifications(user, count));
    }

    // ── Streak ────────────────────────────────────────────────────────────────

    @Operation(summary = "Установить streak напрямую (без создания транзакций)")
    @PostMapping("/seed/streak")
    public Map<String, Object> seedStreak(@AuthenticationPrincipal User user,
                                          @RequestParam(defaultValue = "14") int days) {
        qaService.seedStreak(user, days);
        return Map.of("activeDays", days);
    }

    // ── Full scenario ─────────────────────────────────────────────────────────

    @Operation(summary = "Полный сценарий: регистрация + 3 счёта + 30 расходов + 15 доходов + 5 переводов + категории + контакты + уведомления + streak")
    @PostMapping("/seed/full")
    public QaSeedSummary seedFull(@RequestBody(required = false) Map<String, String> body) {
        String username = body != null ? body.get("username") : null;
        String password = body != null ? body.get("password") : null;
        return qaService.seedFullScenario(username, password);
    }

    // ── Cleanup ───────────────────────────────────────────────────────────────

    @Operation(summary = "Удалить все данные пользователя (сам пользователь остаётся)")
    @DeleteMapping("/users/{userId}/data")
    public ResponseEntity<Void> resetUserData(@PathVariable Long userId) {
        qaService.resetUserData(userId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Удалить ВСЕ данные из БД (кроме системных категорий и достижений)")
    @DeleteMapping("/reset")
    public ResponseEntity<Void> resetAll() {
        qaService.resetAll();
        return ResponseEntity.noContent().build();
    }
}
