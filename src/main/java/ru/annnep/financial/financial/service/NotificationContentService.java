package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.annnep.financial.financial.dto.NotificationContentResponse;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.entity.UserStreak;
import ru.annnep.financial.financial.repository.UserStreakRepository;

@Service
@RequiredArgsConstructor
public class NotificationContentService {

    private final UserStreakRepository streakRepository;

    public NotificationContentResponse getContent(User user) {
        return streakRepository.findById(user.getId())
                .map(this::buildStreakContent)
                .orElse(new NotificationContentResponse(
                        "Финансовый трекер",
                        "Не забудьте записать свои расходы за сегодня!"
                ));
    }

    private NotificationContentResponse buildStreakContent(UserStreak streak) {
        int days = streak.getCurrentStreak();
        if (days > 0) {
            return new NotificationContentResponse(
                    "Ваш страйк: " + days + " " + pluralizeDays(days) + "!",
                    "Не забудьте записать расходы, чтобы не потерять страйк!"
            );
        }
        return new NotificationContentResponse(
                "Финансовый трекер",
                "Начните новый страйк — запишите расходы за сегодня!"
        );
    }

    private String pluralizeDays(int count) {
        int mod10 = count % 10;
        int mod100 = count % 100;
        if (mod10 == 1 && mod100 != 11) return "день";
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) return "дня";
        return "дней";
    }
}
