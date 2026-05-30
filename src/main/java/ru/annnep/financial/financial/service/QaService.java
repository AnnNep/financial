package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import net.datafaker.Faker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.annnep.financial.financial.dto.*;
import ru.annnep.financial.financial.entity.*;
import ru.annnep.financial.financial.repository.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class QaService {

    private final AuthService authService;
    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final ExpenseRepository expenseRepository;
    private final IncomeRepository incomeRepository;
    private final TransferRepository transferRepository;
    private final FriendshipRepository friendshipRepository;
    private final ContactRepository contactRepository;
    private final NotificationService notificationService;
    private final NotificationRepository notificationRepository;
    private final NotificationSettingsRepository notificationSettingsRepository;
    private final UserAchievementRepository userAchievementRepository;
    private final UserStreakRepository streakRepository;

    private final Faker faker = new Faker(new Locale("ru"));

    // ── Users ─────────────────────────────────────────────────────────────────

    public QaUserResponse registerUser(String username, String password) {
        return registerUser(username, password, null, null);
    }

    public QaUserResponse registerUser(String username, String password, String firstName, String lastName) {
        RegisterRequest req = new RegisterRequest();
        req.setUsername(username);
        req.setEmail(username + "@qa-test.com");
        req.setPassword(password);
        req.setFirstName(firstName != null ? firstName : faker.name().firstName());
        req.setLastName(lastName != null ? lastName : faker.name().lastName());

        AuthResponse auth = authService.register(req);
        User user = userRepository.findByUsername(username).orElseThrow();

        return QaUserResponse.builder()
                .userId(user.getId())
                .username(username)
                .password(password)
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .token(auth.getToken())
                .build();
    }

    public QaUserResponse registerRandomUser() {
        String first = faker.name().firstName();
        String last = faker.name().lastName();
        String username = transliterate(first).toLowerCase() + "_" + ThreadLocalRandom.current().nextInt(1000, 9999);
        String password = "QaPass" + ThreadLocalRandom.current().nextInt(1000, 9999);

        RegisterRequest req = new RegisterRequest();
        req.setUsername(username);
        req.setEmail(username + "@qa-test.com");
        req.setPassword(password);
        req.setFirstName(first);
        req.setLastName(last);

        AuthResponse auth = authService.register(req);
        User user = userRepository.findByUsername(username).orElseThrow();

        return QaUserResponse.builder()
                .userId(user.getId())
                .username(username)
                .password(password)
                .email(user.getEmail())
                .firstName(first)
                .lastName(last)
                .token(auth.getToken())
                .build();
    }

    // ── Accounts ──────────────────────────────────────────────────────────────

    public List<Long> seedAccounts(User user, int count) {
        String[] names = {"Основной счёт", "Сберегательный", "Карта Тинькофф", "Наличные",
                "Карта Сбер", "Инвестиции", "Подушка безопасности", "Отпуск"};
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String name = i < names.length ? names[i] : "Счёт " + (i + 1);
            BigDecimal balance = randomDecimal(10_000, 500_000);
            Account account = Account.builder()
                    .owner(user)
                    .name(name)
                    .balance(balance)
                    .build();
            ids.add(accountRepository.save(account).getId());
        }
        return ids;
    }

    // ── Expenses ──────────────────────────────────────────────────────────────

    public int seedExpenses(User user, int count) {
        List<Account> accounts = accountRepository.findAllByOwnerIdOrderByCreatedAtDesc(user.getId());
        if (accounts.isEmpty()) return 0;

        List<Category> expenseCategories = categoryRepository.findAllAccessible(user.getId()).stream()
                .filter(c -> c.getType() == CategoryType.EXPENSE)
                .toList();
        if (expenseCategories.isEmpty()) return 0;

        String[] comments = {"Продукты", "Кофе", "Такси", "Аптека", "Ресторан", "Одежда",
                "Бензин", "Подписка", "Кино", "Подарок", "Доставка еды", "Спортзал",
                "Химчистка", "Книги", "Электроника", "Коммуналка", "Интернет", "Мобильная связь"};

        for (int i = 0; i < count; i++) {
            Account account = randomElement(accounts);
            Category category = randomElement(expenseCategories);
            BigDecimal amount = randomDecimal(50, 15_000);
            LocalDateTime date = randomDateTimeInLastMonths(3);

            Expense expense = Expense.builder()
                    .account(account)
                    .category(category)
                    .amount(amount)
                    .comment(comments[ThreadLocalRandom.current().nextInt(comments.length)])
                    .date(date)
                    .build();
            expenseRepository.save(expense);
            account.setBalance(account.getBalance().subtract(amount));
            accountRepository.save(account);
        }
        return count;
    }

    // ── Incomes ───────────────────────────────────────────────────────────────

    public int seedIncomes(User user, int count) {
        List<Account> accounts = accountRepository.findAllByOwnerIdOrderByCreatedAtDesc(user.getId());
        if (accounts.isEmpty()) return 0;

        List<Category> incomeCategories = categoryRepository.findAllAccessible(user.getId()).stream()
                .filter(c -> c.getType() == CategoryType.INCOME)
                .toList();
        if (incomeCategories.isEmpty()) return 0;

        String[] comments = {"Зарплата", "Фриланс", "Кэшбэк", "Дивиденды", "Подработка",
                "Возврат долга", "Бонус", "Продажа", "Перевод", "Премия"};

        for (int i = 0; i < count; i++) {
            Account account = randomElement(accounts);
            Category category = randomElement(incomeCategories);
            BigDecimal amount = randomDecimal(1_000, 150_000);
            LocalDateTime date = randomDateTimeInLastMonths(3);

            Income income = Income.builder()
                    .account(account)
                    .category(category)
                    .amount(amount)
                    .comment(comments[ThreadLocalRandom.current().nextInt(comments.length)])
                    .date(date)
                    .build();
            incomeRepository.save(income);
            account.setBalance(account.getBalance().add(amount));
            accountRepository.save(account);
        }
        return count;
    }

    // ── Transfers ─────────────────────────────────────────────────────────────

    public int seedTransfers(User user, int count) {
        List<Account> accounts = accountRepository.findAllByOwnerIdOrderByCreatedAtDesc(user.getId());
        if (accounts.size() < 2) return 0;

        String[] comments = {"На сбережения", "Пополнение карты", "Перевод на инвестиции",
                "На повседневные расходы", "Из накоплений"};

        int created = 0;
        for (int i = 0; i < count; i++) {
            Account from = randomElement(accounts);
            Account to;
            do { to = randomElement(accounts); } while (to.getId().equals(from.getId()));

            BigDecimal amount = randomDecimal(1_000, 50_000);

            Transfer transfer = Transfer.builder()
                    .fromAccount(from)
                    .toAccount(to)
                    .amount(amount)
                    .comment(comments[ThreadLocalRandom.current().nextInt(comments.length)])
                    .date(randomDateTimeInLastMonths(3))
                    .build();
            transferRepository.save(transfer);
            from.setBalance(from.getBalance().subtract(amount));
            to.setBalance(to.getBalance().add(amount));
            accountRepository.save(from);
            accountRepository.save(to);
            created++;
        }
        return created;
    }

    // ── Categories ────────────────────────────────────────────────────────────

    public List<Long> seedCategories(User user, int expenseCount, int incomeCount) {
        String[] expenseNames = {"Кофейня", "Домашние животные", "Онлайн-подписки",
                "Хобби", "Путешествия", "Образование", "Красота", "Ремонт"};
        String[] incomeNames = {"Подработка", "Кэшбэк", "Стипендия", "Аренда", "Инвестиции"};

        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < expenseCount && i < expenseNames.length; i++) {
            Category cat = Category.builder()
                    .name(expenseNames[i])
                    .type(CategoryType.EXPENSE)
                    .system(false)
                    .owner(user)
                    .color(randomColor())
                    .build();
            ids.add(categoryRepository.save(cat).getId());
        }
        for (int i = 0; i < incomeCount && i < incomeNames.length; i++) {
            Category cat = Category.builder()
                    .name(incomeNames[i])
                    .type(CategoryType.INCOME)
                    .system(false)
                    .owner(user)
                    .color(randomColor())
                    .build();
            ids.add(categoryRepository.save(cat).getId());
        }
        return ids;
    }

    // ── Friends ───────────────────────────────────────────────────────────────

    public int seedFriends(User user, List<Long> friendUserIds) {
        int created = 0;
        for (Long friendId : friendUserIds) {
            if (user.getId().equals(friendId)) continue;
            if (friendshipRepository.existsByOwnerIdAndFriendId(user.getId(), friendId)) continue;
            User friend = userRepository.findById(friendId).orElse(null);
            if (friend == null) continue;

            friendshipRepository.save(Friendship.builder()
                    .owner(user)
                    .friend(friend)
                    .favorite(ThreadLocalRandom.current().nextBoolean())
                    .build());
            created++;
        }
        return created;
    }

    // ── Contacts ──────────────────────────────────────────────────────────────

    public int seedContacts(User user, int count) {
        for (int i = 0; i < count; i++) {
            Contact contact = Contact.builder()
                    .owner(user)
                    .firstName(faker.name().firstName())
                    .lastName(faker.name().lastName())
                    .phone(faker.phoneNumber().cellPhone())
                    .email(faker.internet().emailAddress())
                    .favorite(ThreadLocalRandom.current().nextInt(5) == 0)
                    .build();
            contactRepository.save(contact);
        }
        return count;
    }

    // ── Notifications ─────────────────────────────────────────────────────────

    public NotificationResponse sendNotification(User user, String type, String title, String body, String payload) {
        NotificationType notifType = NotificationType.valueOf(type);
        return notificationService.createNotification(user, notifType, title, body, payload);
    }

    public int seedNotifications(User user, int count) {
        String[][] templates = {
                {"ACHIEVEMENT", "Новое достижение!", "Вы получили: %s", "{\"achievementId\":%d}"},
                {"FRIEND_REQUEST", "Новый друг!", "%s добавил(а) вас в друзья", "{\"friendId\":%d}"},
                {"STREAK_MILESTONE", "%d активных дней!", "Поздравляем! Вы вели учёт финансов уже %d дней!", "{\"activeDays\":%d}"}
        };
        String[] achievementNames = {"Первый шаг", "Первый расход", "Первый доход", "Накопитель", "Транжира"};

        for (int i = 0; i < count; i++) {
            String[] tpl = templates[ThreadLocalRandom.current().nextInt(templates.length)];
            NotificationType type = NotificationType.valueOf(tpl[0]);
            String title, body, payload;
            int rnd = ThreadLocalRandom.current().nextInt(1, 100);

            switch (type) {
                case ACHIEVEMENT -> {
                    String name = achievementNames[ThreadLocalRandom.current().nextInt(achievementNames.length)];
                    title = tpl[1];
                    body = String.format(tpl[2], name);
                    payload = String.format(tpl[3], rnd);
                }
                case FRIEND_REQUEST -> {
                    title = tpl[1];
                    body = String.format(tpl[2], faker.name().fullName());
                    payload = String.format(tpl[3], rnd);
                }
                case STREAK_MILESTONE -> {
                    int days = List.of(7, 14, 30, 60, 90).get(ThreadLocalRandom.current().nextInt(5));
                    title = String.format(tpl[1], days);
                    body = String.format(tpl[2], days);
                    payload = String.format(tpl[3], days);
                }
                default -> { title = "Test"; body = "Test"; payload = null; }
            }

            notificationRepository.save(Notification.builder()
                    .user(user)
                    .type(type)
                    .title(title)
                    .body(body)
                    .payload(payload)
                    .read(ThreadLocalRandom.current().nextInt(3) == 0)
                    .build());
        }
        return count;
    }

    // ── Streak ────────────────────────────────────────────────────────────────

    public void seedStreak(User user, int days) {
        UserStreak streak = streakRepository.findById(user.getId())
                .orElse(UserStreak.builder()
                        .userId(user.getId())
                        .streakResetCount(0)
                        .build());
        streak.setCurrentStreak(days);
        streak.setLastActivityDate(LocalDate.now());
        streakRepository.save(streak);
    }

    // ── Full scenario ─────────────────────────────────────────────────────────

    @Transactional
    public QaSeedSummary seedFullScenario(String username, String password) {
        if (username == null || username.isBlank()) {
            username = "qa_" + ThreadLocalRandom.current().nextInt(10000, 99999);
        }
        if (password == null || password.isBlank()) {
            password = "QaPass1234";
        }

        QaUserResponse userResp = registerUser(username, password);
        User user = userRepository.findById(userResp.getUserId()).orElseThrow();

        List<Long> categoryIds = seedCategories(user, 3, 2);
        List<Long> accountIds = seedAccounts(user, 3);
        int expenses = seedExpenses(user, 30);
        int incomes = seedIncomes(user, 15);
        int transfers = seedTransfers(user, 5);
        int contacts = seedContacts(user, 10);
        int notifications = seedNotifications(user, 10);
        seedStreak(user, 14);

        return QaSeedSummary.builder()
                .user(userResp)
                .accountIds(accountIds)
                .expensesCreated(expenses)
                .incomesCreated(incomes)
                .transfersCreated(transfers)
                .customCategoryIds(categoryIds)
                .contactsCreated(contacts)
                .notificationsCreated(notifications)
                .activeDays(14)
                .build();
    }

    // ── Cleanup ───────────────────────────────────────────────────────────────

    @Transactional
    public void resetUserData(Long userId) {
        notificationRepository.deleteAll(
                notificationRepository.findByUserIdOrderByCreatedAtDesc(userId,
                        org.springframework.data.domain.Pageable.unpaged()).getContent());
        notificationSettingsRepository.findByUserId(userId).ifPresent(notificationSettingsRepository::delete);
        transferRepository.findAll().stream()
                .filter(t -> t.getFromAccount().getOwner().getId().equals(userId)
                        || t.getToAccount().getOwner().getId().equals(userId))
                .forEach(transferRepository::delete);
        expenseRepository.deleteAll(expenseRepository.findAll().stream()
                .filter(e -> e.getAccount().getOwner().getId().equals(userId)).toList());
        incomeRepository.deleteAll(incomeRepository.findAll().stream()
                .filter(e -> e.getAccount().getOwner().getId().equals(userId)).toList());
        userAchievementRepository.findAllByUserId(userId).forEach(userAchievementRepository::delete);
        friendshipRepository.findAllByOwnerIdOrderByCreatedAtDesc(userId).forEach(friendshipRepository::delete);
        streakRepository.deleteById(userId);
        categoryRepository.findAllAccessible(userId).stream()
                .filter(c -> !c.isSystem())
                .filter(c -> c.getOwner() != null && c.getOwner().getId().equals(userId))
                .forEach(categoryRepository::delete);
        accountRepository.findAllByOwnerIdOrderByCreatedAtDesc(userId).forEach(accountRepository::delete);
    }

    @Transactional
    public void resetAll() {
        notificationRepository.deleteAll();
        notificationSettingsRepository.deleteAll();
        transferRepository.deleteAll();
        expenseRepository.deleteAll();
        incomeRepository.deleteAll();
        userAchievementRepository.deleteAll();
        friendshipRepository.deleteAll();
        streakRepository.deleteAll();
        categoryRepository.findAll().stream().filter(c -> !c.isSystem()).forEach(categoryRepository::delete);
        accountRepository.deleteAll();
        userRepository.deleteAll();
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private BigDecimal randomDecimal(int min, int max) {
        double val = ThreadLocalRandom.current().nextDouble(min, max);
        return BigDecimal.valueOf(val).setScale(2, RoundingMode.HALF_UP);
    }

    private <T> T randomElement(List<T> list) {
        return list.get(ThreadLocalRandom.current().nextInt(list.size()));
    }

    private LocalDateTime randomDateTimeInLastMonths(int months) {
        LocalDate start = LocalDate.now().minusMonths(months);
        long days = java.time.temporal.ChronoUnit.DAYS.between(start, LocalDate.now());
        LocalDate date = start.plusDays(ThreadLocalRandom.current().nextLong(days + 1));
        LocalTime time = LocalTime.of(
                ThreadLocalRandom.current().nextInt(8, 22),
                ThreadLocalRandom.current().nextInt(0, 60));
        return LocalDateTime.of(date, time);
    }

    private String randomColor() {
        return String.format("#%06X", ThreadLocalRandom.current().nextInt(0xFFFFFF + 1));
    }

    private String transliterate(String text) {
        Map<Character, String> map = Map.ofEntries(
                Map.entry('а', "a"), Map.entry('б', "b"), Map.entry('в', "v"), Map.entry('г', "g"),
                Map.entry('д', "d"), Map.entry('е', "e"), Map.entry('ж', "zh"), Map.entry('з', "z"),
                Map.entry('и', "i"), Map.entry('й', "y"), Map.entry('к', "k"), Map.entry('л', "l"),
                Map.entry('м', "m"), Map.entry('н', "n"), Map.entry('о', "o"), Map.entry('п', "p"),
                Map.entry('р', "r"), Map.entry('с', "s"), Map.entry('т', "t"), Map.entry('у', "u"),
                Map.entry('ф', "f"), Map.entry('х', "kh"), Map.entry('ц', "ts"), Map.entry('ч', "ch"),
                Map.entry('ш', "sh"), Map.entry('щ', "sch"), Map.entry('ъ', ""), Map.entry('ы', "y"),
                Map.entry('ь', ""), Map.entry('э', "e"), Map.entry('ю', "yu"), Map.entry('я', "ya")
        );
        StringBuilder sb = new StringBuilder();
        for (char c : text.toLowerCase().toCharArray()) {
            sb.append(map.getOrDefault(c, String.valueOf(c)));
        }
        return sb.toString();
    }
}
