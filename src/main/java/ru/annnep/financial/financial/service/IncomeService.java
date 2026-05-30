package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.annnep.financial.financial.dto.IncomeRequest;
import ru.annnep.financial.financial.dto.IncomeResponse;
import ru.annnep.financial.financial.entity.Account;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.entity.Income;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.entity.UserCategoryOverride;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.IncomeRepository;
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
public class IncomeService {

    private final IncomeRepository               incomeRepository;
    private final AccountRepository              accountRepository;
    private final CategoryRepository             categoryRepository;
    private final UserCategoryOverrideRepository overrideRepository;
    private final AchievementGrantService        achievementGrantService;
    private final StreakService                  streakService;

    public Page<IncomeResponse> getAll(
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

        String categoryIdsCsv = toCsv(categoryIds);

        Page<Income> page = incomeRepository.findPageByOwnerFiltered(
                user.getId(), accountId, from, to, amountFrom, amountTo, categoryIdsCsv, pageable);

        List<IncomeResponse> content = page.getContent()
                .stream()
                .filter(i -> categoryType == null || i.getCategory().getType() == categoryType)
                .map(i -> IncomeResponse.from(i, overrides.get(i.getCategory().getId())))
                .toList();

        return new PageImpl<>(content, pageable, page.getTotalElements());
    }

    public IncomeResponse getById(User user, Long id) {
        Income income = findOwned(user, id);
        UserCategoryOverride override = overrideRepository
                .findByUserIdAndCategoryId(user.getId(), income.getCategory().getId())
                .orElse(null);
        return IncomeResponse.from(income, override);
    }

    @Transactional
    public IncomeResponse create(User user, IncomeRequest request) {
        validate(request);
        Account  account  = resolveAccount(user, request.getAccountId());
        Category category = resolveCategory(user, request.getCategoryId());

        account.setBalance(account.getBalance().add(request.getAmount()));
        accountRepository.save(account);

        Income income = Income.builder()
                .account(account)
                .category(category)
                .amount(request.getAmount())
                .comment(request.getComment())
                .date(request.getDate() != null ? request.getDate() : LocalDateTime.now())
                .build();
        Income saved = incomeRepository.save(income);
        achievementGrantService.checkAfterIncome(user, saved);
        streakService.recordActivity(user);
        UserCategoryOverride override = overrideRepository
                .findByUserIdAndCategoryId(user.getId(), saved.getCategory().getId())
                .orElse(null);
        return IncomeResponse.from(saved, override);
    }

    @Transactional
    public IncomeResponse update(User user, Long id, IncomeRequest request) {
        validate(request);
        Income   income     = findOwned(user, id);
        Account  newAccount = resolveAccount(user, request.getAccountId());
        Category category   = resolveCategory(user, request.getCategoryId());

        Account    oldAccount = income.getAccount();
        BigDecimal oldAmount  = income.getAmount();

        if (oldAccount.getId().equals(newAccount.getId())) {
            oldAccount.setBalance(oldAccount.getBalance().subtract(oldAmount).add(request.getAmount()));
            accountRepository.save(oldAccount);
        } else {
            oldAccount.setBalance(oldAccount.getBalance().subtract(oldAmount));
            accountRepository.save(oldAccount);
            newAccount.setBalance(newAccount.getBalance().add(request.getAmount()));
            accountRepository.save(newAccount);
        }

        income.setAccount(newAccount);
        income.setCategory(category);
        income.setAmount(request.getAmount());
        income.setComment(request.getComment());
        if (request.getDate() != null) {
            income.setDate(request.getDate());
        }
        Income saved = incomeRepository.save(income);
        UserCategoryOverride override = overrideRepository
                .findByUserIdAndCategoryId(user.getId(), saved.getCategory().getId())
                .orElse(null);
        return IncomeResponse.from(saved, override);
    }

    @Transactional
    public void delete(User user, Long id) {
        Income  income  = findOwned(user, id);
        Account account = income.getAccount();
        account.setBalance(account.getBalance().subtract(income.getAmount()));
        accountRepository.save(account);
        incomeRepository.delete(income);
    }

    // ── private helpers ───────────────────────────────────────────────────────

    private Income findOwned(User user, Long id) {
        return incomeRepository.findByIdAndOwner(id, user.getId())
                .orElseThrow(() -> new NoSuchElementException("Income not found: " + id));
    }

    private Account resolveAccount(User user, Long accountId) {
        return accountRepository.findByIdAndOwnerId(accountId, user.getId())
                .orElseThrow(() -> new NoSuchElementException("Account not found: " + accountId));
    }

    private Category resolveCategory(User user, Long categoryId) {
        Category category = categoryRepository.findAccessibleById(categoryId, user.getId())
                .orElseThrow(() -> new NoSuchElementException("Category not found: " + categoryId));
        if (category.getType() != CategoryType.INCOME) {
            throw new IllegalArgumentException("Category is not an income category");
        }
        return category;
    }

    private static String toCsv(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return null;
        return ids.stream().map(Object::toString).collect(Collectors.joining(","));
    }

    private void validate(IncomeRequest request) {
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
