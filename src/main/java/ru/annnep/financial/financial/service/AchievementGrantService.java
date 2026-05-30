package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.annnep.financial.financial.entity.Achievement;
import ru.annnep.financial.financial.entity.Expense;
import ru.annnep.financial.financial.entity.Income;
import ru.annnep.financial.financial.entity.NotificationType;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.entity.UserAchievement;
import ru.annnep.financial.financial.entity.UserStreak;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.AchievementRepository;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.ExpenseRepository;
import ru.annnep.financial.financial.repository.FriendshipRepository;
import ru.annnep.financial.financial.repository.IncomeRepository;
import ru.annnep.financial.financial.repository.UserAchievementRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AchievementGrantService {

    private final NotificationService notificationService;

    // Achievement names (must match DB exactly)
    private static final String FIRST_STEP              = "Первый шаг";
    private static final String FIRST_EXPENSE           = "Первый расход";
    private static final String FIRST_INCOME            = "Первый доход";
    private static final String FIRST_FRIEND            = "Первый друг";
    private static final String RESTAURANT_LOVER        = "Любитель ресторанов и кафе";
    private static final String BIG_SPENDER             = "Транжира";
    private static final String MILLIONAIRE             = "Миллионер";
    private static final String ACTIVE_USER             = "Активный пользователь";
    private static final String CATEGORY_MASTER         = "Мастер категорий";
    private static final String INCOME_COLLECTOR        = "Накопитель";
    private static final String REGULAR_PAYER           = "Постоянный плательщик";
    private static final String HUNDRED_THOUSAND        = "Сотня тысяч";

    private static final String STREAK_30       = "30 дней в строю";
    private static final String STREAK_60       = "60 дней в строю";
    private static final String STREAK_90       = "90 дней в строю";
    private static final String RESTLESS_1      = "Неугомонный I";
    private static final String RESTLESS_2      = "Неугомонный II";
    private static final String RESTLESS_3      = "Неугомонный III";

    private static final String RESTAURANT_CATEGORY     = "Рестораны и кафе";
    private static final BigDecimal RESTAURANT_LIMIT    = new BigDecimal("30000");
    private static final BigDecimal BIG_SPEND_THRESHOLD = new BigDecimal("10000");
    private static final BigDecimal MILLIONAIRE_BALANCE = new BigDecimal("1000000");
    private static final BigDecimal HUNDRED_K           = new BigDecimal("100000");

    private final AchievementRepository     achievementRepository;
    private final UserAchievementRepository userAchievementRepository;
    private final ExpenseRepository         expenseRepository;
    private final IncomeRepository          incomeRepository;
    private final FriendshipRepository      friendshipRepository;
    private final CategoryRepository        categoryRepository;
    private final AccountRepository         accountRepository;

    @Transactional
    public void checkAfterRegistration(User user) {
        grantIfNotYet(user, FIRST_STEP);
    }

    @Transactional
    public void checkAfterExpense(User user, Expense expense) {
        // First expense
        if (expenseRepository.countByOwner(user.getId()) == 1) {
            grantIfNotYet(user, FIRST_EXPENSE);
        }

        // Big single expense
        if (expense.getAmount().compareTo(BIG_SPEND_THRESHOLD) >= 0) {
            grantIfNotYet(user, BIG_SPENDER);
        }

        // Restaurant lover: >30k in "Рестораны и кафе" in current month
        LocalDate today = LocalDate.now();
        LocalDateTime monthStart = today.withDayOfMonth(1).atStartOfDay();
        LocalDateTime monthEnd   = monthStart.plusMonths(1);
        BigDecimal monthlyRestaurant = expenseRepository
                .sumByCategoryAndOwnerBetween(user.getId(), RESTAURANT_CATEGORY, monthStart, monthEnd);
        if (monthlyRestaurant.compareTo(RESTAURANT_LIMIT) > 0) {
            grantIfNotYet(user, RESTAURANT_LOVER);
        }

        // 30+ expenses
        if (expenseRepository.countByOwner(user.getId()) >= 30) {
            grantIfNotYet(user, REGULAR_PAYER);
        }
    }

    @Transactional
    public void checkAfterIncome(User user, Income income) {
        // First income
        if (incomeRepository.countByOwner(user.getId()) == 1) {
            grantIfNotYet(user, FIRST_INCOME);
        }

        // 10+ incomes
        if (incomeRepository.countByOwner(user.getId()) >= 10) {
            grantIfNotYet(user, INCOME_COLLECTOR);
        }

        // Total income >= 100k
        BigDecimal totalIncome = incomeRepository.sumAmountByOwner(user.getId());
        if (totalIncome.compareTo(HUNDRED_K) >= 0) {
            grantIfNotYet(user, HUNDRED_THOUSAND);
        }

        // Total balance >= 1M
        BigDecimal totalBalance = accountRepository.sumBalanceByOwnerId(user.getId());
        if (totalBalance.compareTo(MILLIONAIRE_BALANCE) >= 0) {
            grantIfNotYet(user, MILLIONAIRE);
        }
    }

    @Transactional
    public void checkAfterFriendship(User user) {
        long count = friendshipRepository.countByOwnerId(user.getId());
        if (count == 1) {
            grantIfNotYet(user, FIRST_FRIEND);
        }
        if (count >= 5) {
            grantIfNotYet(user, ACTIVE_USER);
        }
    }

    @Transactional
    public void checkAfterCategory(User user) {
        if (categoryRepository.countUserCategoriesByOwnerId(user.getId()) >= 5) {
            grantIfNotYet(user, CATEGORY_MASTER);
        }
    }

    @Transactional
    public void checkAfterStreak(User user, UserStreak streak) {
        if (streak.getCurrentStreak() >= 30) grantIfNotYet(user, STREAK_30);
        if (streak.getCurrentStreak() >= 60) grantIfNotYet(user, STREAK_60);
        if (streak.getCurrentStreak() >= 90) grantIfNotYet(user, STREAK_90);
        if (streak.getStreakResetCount() >= 5)  grantIfNotYet(user, RESTLESS_1);
        if (streak.getStreakResetCount() >= 10) grantIfNotYet(user, RESTLESS_2);
        if (streak.getStreakResetCount() >= 15) grantIfNotYet(user, RESTLESS_3);
    }

    private void grantIfNotYet(User user, String achievementName) {
        achievementRepository.findByName(achievementName).ifPresent(achievement -> {
            if (!userAchievementRepository.existsByUserIdAndAchievementId(user.getId(), achievement.getId())) {
                userAchievementRepository.save(UserAchievement.builder()
                        .user(user)
                        .achievement(achievement)
                        .build());
                notificationService.createNotification(
                        user,
                        NotificationType.ACHIEVEMENT,
                        "Новое достижение!",
                        "Вы получили: " + achievementName,
                        "{\"achievementId\":" + achievement.getId() + "}"
                );
            }
        });
    }
}
