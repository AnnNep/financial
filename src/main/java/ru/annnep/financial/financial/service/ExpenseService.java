package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.annnep.financial.financial.dto.ExpenseRequest;
import ru.annnep.financial.financial.dto.ExpenseResponse;
import ru.annnep.financial.financial.entity.Account;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.entity.Expense;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.entity.UserCategoryOverride;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.ExpenseRepository;
import ru.annnep.financial.financial.repository.UserCategoryOverrideRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExpenseService {

    private final ExpenseRepository              expenseRepository;
    private final AccountRepository              accountRepository;
    private final CategoryRepository             categoryRepository;
    private final UserCategoryOverrideRepository overrideRepository;
    private final AchievementGrantService        achievementGrantService;
    private final StreakService                  streakService;

    public Page<ExpenseResponse> getAll(
            User user,
            Long accountId,
            List<Long> categoryIds,
            CategoryType categoryType,
            LocalDate date,
            LocalDate dateFrom,
            LocalDate dateTo,
            BigDecimal amountFrom,
            BigDecimal amountTo,
            Pageable pageable) {

        LocalDateTime from = null;
        LocalDateTime to   = null;
        if (date != null) {
            from = date.atStartOfDay();
            to   = date.plusDays(1).atStartOfDay();
        } else {
            if (dateFrom != null) from = dateFrom.atStartOfDay();
            if (dateTo   != null) to   = dateTo.plusDays(1).atStartOfDay();
        }

        Map<Long, UserCategoryOverride> overrides = overrideRepository.findAllByUserId(user.getId())
                .stream()
                .collect(Collectors.toMap(o -> o.getCategory().getId(), Function.identity()));

        // categoryIds → CSV string for SQL-level filtering (avoids in-memory pagination bug).
        // categoryType stays in-memory: requires a categories JOIN not present in the native SQL,
        // and expense categories are always EXPENSE type in practice.
        String categoryIdsCsv = toCsv(categoryIds);

        Page<Expense> page = expenseRepository.findPageByOwnerFiltered(
                user.getId(), accountId, from, to, amountFrom, amountTo, categoryIdsCsv, pageable);

        List<ExpenseResponse> content = page.getContent()
                .stream()
                .filter(e -> categoryType == null || e.getCategory().getType() == categoryType)
                .map(e -> ExpenseResponse.from(e, overrides.get(e.getCategory().getId())))
                .toList();

        return new PageImpl<>(content, pageable, page.getTotalElements());
    }

    public ExpenseResponse getById(User user, Long id) {
        Expense expense = findOwned(user, id);
        UserCategoryOverride override = overrideRepository
                .findByUserIdAndCategoryId(user.getId(), expense.getCategory().getId())
                .orElse(null);
        return ExpenseResponse.from(expense, override);
    }

    @Transactional
    public ExpenseResponse create(User user, ExpenseRequest request) {
        validate(request);
        Account  account  = resolveAccount(user, request.getAccountId());
        Category category = resolveCategory(user, request.getCategoryId());

        account.setBalance(account.getBalance().subtract(request.getAmount()));
        accountRepository.save(account);

        Expense expense = Expense.builder()
                .account(account)
                .category(category)
                .amount(request.getAmount())
                .comment(request.getComment())
                .date(request.getDate() != null ? request.getDate() : LocalDateTime.now())
                .build();
        Expense saved = expenseRepository.save(expense);
        achievementGrantService.checkAfterExpense(user, saved);
        streakService.recordActivity(user);
        UserCategoryOverride override = overrideRepository
                .findByUserIdAndCategoryId(user.getId(), saved.getCategory().getId())
                .orElse(null);
        return ExpenseResponse.from(saved, override);
    }

    @Transactional
    public ExpenseResponse update(User user, Long id, ExpenseRequest request) {
        validate(request);
        Expense  expense     = findOwned(user, id);
        Account  newAccount  = resolveAccount(user, request.getAccountId());
        Category category    = resolveCategory(user, request.getCategoryId());

        Account oldAccount = expense.getAccount();
        BigDecimal oldAmount = expense.getAmount();

        if (oldAccount.getId().equals(newAccount.getId())) {
            oldAccount.setBalance(oldAccount.getBalance().add(oldAmount).subtract(request.getAmount()));
            accountRepository.save(oldAccount);
        } else {
            oldAccount.setBalance(oldAccount.getBalance().add(oldAmount));
            accountRepository.save(oldAccount);
            newAccount.setBalance(newAccount.getBalance().subtract(request.getAmount()));
            accountRepository.save(newAccount);
        }

        expense.setAccount(newAccount);
        expense.setCategory(category);
        expense.setAmount(request.getAmount());
        expense.setComment(request.getComment());
        if (request.getDate() != null) {
            expense.setDate(request.getDate());
        }
        Expense saved = expenseRepository.save(expense);
        UserCategoryOverride override = overrideRepository
                .findByUserIdAndCategoryId(user.getId(), saved.getCategory().getId())
                .orElse(null);
        return ExpenseResponse.from(saved, override);
    }

    @Transactional
    public void delete(User user, Long id) {
        Expense expense = findOwned(user, id);
        Account account = expense.getAccount();
        account.setBalance(account.getBalance().add(expense.getAmount()));
        accountRepository.save(account);
        expenseRepository.delete(expense);
    }

    // ── private helpers ───────────────────────────────────────────────────────

    private Expense findOwned(User user, Long id) {
        return expenseRepository.findByIdAndOwner(id, user.getId())
                .orElseThrow(() -> new NoSuchElementException("Expense not found: " + id));
    }

    private Account resolveAccount(User user, Long accountId) {
        return accountRepository.findByIdAndOwnerId(accountId, user.getId())
                .orElseThrow(() -> new NoSuchElementException("Account not found: " + accountId));
    }

    private Category resolveCategory(User user, Long categoryId) {
        Category category = categoryRepository.findAccessibleById(categoryId, user.getId())
                .orElseThrow(() -> new NoSuchElementException("Category not found: " + categoryId));
        if (category.getType() != CategoryType.EXPENSE) {
            throw new IllegalArgumentException("Category is not an expense category");
        }
        return category;
    }

    /** Converts a list of IDs to a PostgreSQL-compatible CSV string, or null if list is empty. */
    private static String toCsv(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return null;
        return ids.stream().map(Object::toString).collect(Collectors.joining(","));
    }

    private void validate(ExpenseRequest request) {
        if (request.getAccountId() == null) {
            throw new IllegalArgumentException("accountId is required");
        }
        if (request.getCategoryId() == null) {
            throw new IllegalArgumentException("categoryId is required");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("amount must be greater than zero");
        }
    }
}
