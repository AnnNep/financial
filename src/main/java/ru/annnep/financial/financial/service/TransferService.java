package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.annnep.financial.financial.dto.TransferRequest;
import ru.annnep.financial.financial.dto.TransferResponse;
import ru.annnep.financial.financial.entity.Account;
import ru.annnep.financial.financial.entity.Transfer;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.TransferRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TransferService {

    private final TransferRepository transferRepository;
    private final AccountRepository  accountRepository;
    private final StreakService       streakService;

    public List<TransferResponse> getAll(User user) {
        return transferRepository.findAllByOwner(user.getId())
                .stream()
                .map(TransferResponse::from)
                .toList();
    }

    public TransferResponse getById(User user, Long id) {
        return TransferResponse.from(findOwned(user, id));
    }

    @Transactional
    public TransferResponse create(User user, TransferRequest request) {
        validate(request);

        Account from = resolveAccount(user, request.getFromAccountId());
        Account to   = resolveAccount(user, request.getToAccountId());

        if (from.getBalance().compareTo(request.getAmount()) < 0) {
            throw new IllegalArgumentException("Insufficient funds: account balance is " + from.getBalance());
        }

        from.setBalance(from.getBalance().subtract(request.getAmount()));
        to.setBalance(to.getBalance().add(request.getAmount()));
        accountRepository.save(from);
        accountRepository.save(to);

        Transfer transfer = Transfer.builder()
                .fromAccount(from)
                .toAccount(to)
                .amount(request.getAmount())
                .comment(request.getComment())
                .date(request.getDate() != null ? request.getDate() : LocalDateTime.now())
                .build();
        Transfer saved = transferRepository.save(transfer);
        streakService.recordActivity(user);
        return TransferResponse.from(saved);
    }

    @Transactional
    public TransferResponse update(User user, Long id, TransferRequest request) {
        validate(request);
        Transfer transfer = findOwned(user, id);

        // Откатываем старый перевод
        Account oldFrom = transfer.getFromAccount();
        Account oldTo   = transfer.getToAccount();
        oldFrom.setBalance(oldFrom.getBalance().add(transfer.getAmount()));
        oldTo.setBalance(oldTo.getBalance().subtract(transfer.getAmount()));
        accountRepository.save(oldFrom);
        accountRepository.save(oldTo);

        // Применяем новый перевод
        Account newFrom = resolveAccount(user, request.getFromAccountId());
        Account newTo   = resolveAccount(user, request.getToAccountId());

        if (newFrom.getBalance().compareTo(request.getAmount()) < 0) {
            throw new IllegalArgumentException("Insufficient funds: account balance is " + newFrom.getBalance());
        }

        newFrom.setBalance(newFrom.getBalance().subtract(request.getAmount()));
        newTo.setBalance(newTo.getBalance().add(request.getAmount()));
        accountRepository.save(newFrom);
        accountRepository.save(newTo);

        transfer.setFromAccount(newFrom);
        transfer.setToAccount(newTo);
        transfer.setAmount(request.getAmount());
        transfer.setComment(request.getComment());
        if (request.getDate() != null) {
            transfer.setDate(request.getDate());
        }
        return TransferResponse.from(transferRepository.save(transfer));
    }

    @Transactional
    public void delete(User user, Long id) {
        Transfer transfer = findOwned(user, id);
        Account from = transfer.getFromAccount();
        Account to   = transfer.getToAccount();
        from.setBalance(from.getBalance().add(transfer.getAmount()));
        to.setBalance(to.getBalance().subtract(transfer.getAmount()));
        accountRepository.save(from);
        accountRepository.save(to);
        transferRepository.delete(transfer);
    }

    // ── private helpers ───────────────────────────────────────────────────────

    private Transfer findOwned(User user, Long id) {
        return transferRepository.findByIdAndOwner(id, user.getId())
                .orElseThrow(() -> new NoSuchElementException("Transfer not found: " + id));
    }

    private Account resolveAccount(User user, Long accountId) {
        return accountRepository.findByIdAndOwnerId(accountId, user.getId())
                .orElseThrow(() -> new NoSuchElementException("Account not found: " + accountId));
    }

    private void validate(TransferRequest request) {
        if (request.getFromAccountId() == null) {
            throw new IllegalArgumentException("fromAccountId is required");
        }
        if (request.getToAccountId() == null) {
            throw new IllegalArgumentException("toAccountId is required");
        }
        if (request.getFromAccountId().equals(request.getToAccountId())) {
            throw new IllegalArgumentException("fromAccountId and toAccountId must be different");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("amount must be greater than zero");
        }
    }
}
