package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.annnep.financial.financial.dto.AccountRequest;
import ru.annnep.financial.financial.dto.AccountResponse;
import ru.annnep.financial.financial.entity.Account;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.entity.Expense;
import ru.annnep.financial.financial.entity.Income;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.ExpenseRepository;
import ru.annnep.financial.financial.repository.IncomeRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountService {

    private final AccountRepository  accountRepository;
    private final CategoryRepository categoryRepository;
    private final IncomeRepository   incomeRepository;
    private final ExpenseRepository  expenseRepository;
    private final AchievementGrantService achievementGrantService;
    private final StreakService           streakService;

    public List<AccountResponse> getAll(User owner) {
        return accountRepository.findAllByOwnerIdOrderByCreatedAtDesc(owner.getId())
                .stream()
                .map(AccountResponse::from)
                .toList();
    }

    public AccountResponse getById(User owner, Long accountId) {
        return AccountResponse.from(findOwned(owner, accountId));
    }

    public BigDecimal getTotalBalance(User owner) {
        return accountRepository.sumBalanceByOwnerId(owner.getId());
    }

    @Transactional
    public AccountResponse create(User owner, AccountRequest request) {
        if (request.getName() == null || request.getName().isBlank()) {
            throw new IllegalArgumentException("Account name must not be blank");
        }
        Account account = Account.builder()
                .owner(owner)
                .name(request.getName().strip())
                .balance(request.getBalance() != null ? request.getBalance() : BigDecimal.ZERO)
                .build();
        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional
    public AccountResponse rename(User owner, Long accountId, String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Account name must not be blank");
        }
        Account account = findOwned(owner, accountId);
        account.setName(name.strip());
        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional
    public AccountResponse setBalance(User owner, Long accountId, BigDecimal balance) {
        if (balance == null) {
            throw new IllegalArgumentException("Balance must not be null");
        }
        Account account = findOwned(owner, accountId);
        account.setBalance(balance);
        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional
    public AccountResponse adjustBalance(User owner, Long accountId, BigDecimal newBalance) {
        if (newBalance == null) {
            throw new IllegalArgumentException("Balance must not be null");
        }
        Account account = findOwned(owner, accountId);
        BigDecimal diff = newBalance.subtract(account.getBalance());

        if (diff.compareTo(BigDecimal.ZERO) == 0) {
            return AccountResponse.from(account);
        }

        account.setBalance(newBalance);
        accountRepository.save(account);

        if (diff.compareTo(BigDecimal.ZERO) > 0) {
            Category category = categoryRepository
                    .findByNameAndSystemTrueAndType("Разное", CategoryType.INCOME)
                    .orElseThrow(() -> new IllegalStateException("System category 'Разное' (INCOME) not found"));
            Income income = Income.builder()
                    .account(account)
                    .category(category)
                    .amount(diff)
                    .date(LocalDateTime.now())
                    .build();
            Income saved = incomeRepository.save(income);
            achievementGrantService.checkAfterIncome(owner, saved);
        } else {
            Category category = categoryRepository
                    .findByNameAndSystemTrueAndType("Разное", CategoryType.EXPENSE)
                    .orElseThrow(() -> new IllegalStateException("System category 'Разное' (EXPENSE) not found"));
            Expense expense = Expense.builder()
                    .account(account)
                    .category(category)
                    .amount(diff.negate())
                    .date(LocalDateTime.now())
                    .build();
            Expense saved = expenseRepository.save(expense);
            achievementGrantService.checkAfterExpense(owner, saved);
        }

        streakService.recordActivity(owner);
        return AccountResponse.from(account);
    }

    @Transactional
    public void delete(User owner, Long accountId) {
        Account account = findOwned(owner, accountId);
        accountRepository.delete(account);
    }

    private Account findOwned(User owner, Long accountId) {
        return accountRepository.findByIdAndOwnerId(accountId, owner.getId())
                .orElseThrow(() -> new NoSuchElementException("Account not found: " + accountId));
    }
}
