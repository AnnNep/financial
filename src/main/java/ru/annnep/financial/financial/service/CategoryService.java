package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.annnep.financial.financial.dto.CategoryRequest;
import ru.annnep.financial.financial.dto.CategoryResponse;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.entity.UserCategoryOverride;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.ExpenseRepository;
import ru.annnep.financial.financial.repository.IncomeRepository;
import ru.annnep.financial.financial.repository.UserCategoryOverrideRepository;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryService {

    private static final String DEFAULT_COLOR = "#607D8B";
    private static final Pattern COLOR_PATTERN = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    private final CategoryRepository             categoryRepository;
    private final UserCategoryOverrideRepository overrideRepository;
    private final ExpenseRepository              expenseRepository;
    private final IncomeRepository               incomeRepository;
    private final AccountRepository              accountRepository;
    private final AchievementGrantService        achievementGrantService;

    public List<CategoryResponse> getAll(User user, CategoryType type) {
        Map<Long, UserCategoryOverride> overrides = overrideRepository.findAllByUserId(user.getId())
                .stream()
                .collect(Collectors.toMap(o -> o.getCategory().getId(), Function.identity()));

        List<Category> categories = type != null
                ? categoryRepository.findAllAccessibleByType(user.getId(), type)
                : categoryRepository.findAllAccessible(user.getId());

        return categories.stream()
                .map(c -> CategoryResponse.from(c, overrides.get(c.getId())))
                .toList();
    }

    public CategoryResponse getById(User user, Long id) {
        Category category = findAccessible(user, id);
        UserCategoryOverride override = overrideRepository
                .findByUserIdAndCategoryId(user.getId(), id)
                .orElse(null);
        return CategoryResponse.from(category, override);
    }

    @Transactional
    public CategoryResponse create(User user, CategoryRequest request) {
        validateName(request.getName());
        if (request.getType() == null) {
            throw new IllegalArgumentException("type is required (EXPENSE or INCOME)");
        }
        Category category = Category.builder()
                .name(request.getName().strip())
                .type(request.getType())
                .system(false)
                .owner(user)
                .color(resolveColor(request.getColor()))
                .build();
        CategoryResponse response = CategoryResponse.from(categoryRepository.save(category));
        achievementGrantService.checkAfterCategory(user);
        return response;
    }

    @Transactional
    public CategoryResponse update(User user, Long id, CategoryRequest request) {
        validateName(request.getName());
        Category category = findAccessible(user, id);

        if (category.isSystem()) {
            return upsertOverride(user, category, request);
        }

        category.setName(request.getName().strip());
        if (request.getColor() != null && !request.getColor().isBlank()) {
            validateColor(request.getColor());
            category.setColor(request.getColor());
        }
        return CategoryResponse.from(categoryRepository.save(category));
    }

    @Transactional
    public void delete(User user, Long id) {
        Category category = findAccessible(user, id);
        if (category.isSystem()) {
            throw new IllegalArgumentException("System categories cannot be deleted");
        }

        expenseRepository.findAllByCategoryId(id).forEach(expense -> {
            expense.getAccount().setBalance(expense.getAccount().getBalance().add(expense.getAmount()));
            accountRepository.save(expense.getAccount());
            expenseRepository.delete(expense);
        });

        incomeRepository.findAllByCategoryId(id).forEach(income -> {
            income.getAccount().setBalance(income.getAccount().getBalance().subtract(income.getAmount()));
            accountRepository.save(income.getAccount());
            incomeRepository.delete(income);
        });

        categoryRepository.delete(category);
    }

    // ── private helpers ───────────────────────────────────────────────────────

    private CategoryResponse upsertOverride(User user, Category category, CategoryRequest request) {
        String newName  = request.getName().strip();
        String newColor = null;
        if (request.getColor() != null && !request.getColor().isBlank()) {
            validateColor(request.getColor());
            newColor = request.getColor();
        }

        UserCategoryOverride override = overrideRepository
                .findByUserIdAndCategoryId(user.getId(), category.getId())
                .orElseGet(() -> UserCategoryOverride.builder()
                        .user(user)
                        .category(category)
                        .build());

        override.setName(newName);
        if (newColor != null) {
            override.setColor(newColor);
        }
        overrideRepository.save(override);
        return CategoryResponse.from(category, override);
    }

    private Category findAccessible(User user, Long id) {
        return categoryRepository.findAccessibleById(id, user.getId())
                .orElseThrow(() -> new NoSuchElementException("Category not found: " + id));
    }

    private void validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Category name must not be blank");
        }
    }

    private void validateColor(String color) {
        if (!COLOR_PATTERN.matcher(color).matches()) {
            throw new IllegalArgumentException("Color must be in #RRGGBB format");
        }
    }

    private String resolveColor(String color) {
        if (color == null || color.isBlank()) {
            return DEFAULT_COLOR;
        }
        validateColor(color);
        return color;
    }
}
