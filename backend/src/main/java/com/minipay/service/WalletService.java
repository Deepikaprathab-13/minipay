package com.minipay.service;

import com.minipay.dto.Dtos.PageResponse;
import com.minipay.dto.Dtos.TopUpRequest;
import com.minipay.dto.Dtos.TransactionResponse;
import com.minipay.dto.Dtos.TransferRequest;
import com.minipay.dto.Dtos.WalletResponse;
import com.minipay.exception.ApiException;
import com.minipay.model.TransactionType;
import com.minipay.model.Wallet;
import com.minipay.model.WalletTransaction;
import com.minipay.repository.WalletRepository;
import com.minipay.repository.WalletTransactionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * All money logic lives here.
 *
 * Why the transfer is safe:
 *  1. @Transactional  - debit + credit + ledger row happen together (all or nothing).
 *  2. Row locks       - both wallets are locked with SELECT ... FOR UPDATE, so two transfers
 *                       can never read the same old balance (no lost updates).
 *  3. Lock ordering   - wallets are always locked in ascending id order, so A->B and B->A
 *                       at the same time cannot deadlock each other.
 *  4. Idempotency key - a retried request (double click, network retry) is applied only once.
 */
@Service
public class WalletService {

    static final BigDecimal MAX_TOPUP = new BigDecimal("100000.00");
    static final BigDecimal MAX_TRANSFER = new BigDecimal("50000.00");

    private final WalletRepository wallets;
    private final WalletTransactionRepository transactions;

    public WalletService(WalletRepository wallets, WalletTransactionRepository transactions) {
        this.wallets = wallets;
        this.transactions = transactions;
    }

    @Transactional(readOnly = true)
    public WalletResponse getWallet(String email) {
        Wallet wallet = walletOf(email);
        return new WalletResponse(wallet.getUser().getName(), wallet.getUser().getEmail(), wallet.getBalance());
    }

    /** Demo "add money". There is no real payment gateway, so the money is simply credited. */
    @Transactional
    public TransactionResponse topUp(String email, TopUpRequest request) {
        BigDecimal amount = money(request.amount());
        if (amount.compareTo(MAX_TOPUP) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You can add at most 100000.00 at a time");
        }
        Wallet wallet = lock(walletIdOf(email));
        wallet.setBalance(wallet.getBalance().add(amount));

        WalletTransaction tx = new WalletTransaction();
        tx.setType(TransactionType.TOPUP);
        tx.setToWallet(wallet);
        tx.setAmount(amount);
        tx.setNote(clean(request.note()));
        transactions.save(tx);
        return toResponse(tx, wallet.getId());
    }

    @Transactional
    public TransactionResponse transfer(String senderEmail, TransferRequest request, String idempotencyKey) {
        // Only ids here. The wallet rows are loaded AFTER they are locked (so balances are never stale).
        Long senderId = walletIdOf(senderEmail);
        String key = clean(idempotencyKey);

        // Same key sent again -> return the original result, do NOT move money a second time.
        if (key != null) {
            var existing = transactions.findByFromWalletIdAndIdempotencyKey(senderId, key);
            if (existing.isPresent()) {
                return toResponse(existing.get(), senderId);
            }
        }

        String toEmail = request.toEmail().trim().toLowerCase();
        if (toEmail.equals(senderEmail)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot send money to yourself");
        }
        Long receiverId = wallets.findIdByUserEmail(toEmail)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No MiniPay account found for that email"));

        BigDecimal amount = money(request.amount());
        if (amount.compareTo(MAX_TRANSFER) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You can send at most 50000.00 in one transfer");
        }

        // Lock both wallets, always the lower id first (prevents deadlocks).
        long firstId = Math.min(senderId, receiverId);
        long secondId = Math.max(senderId, receiverId);
        Wallet first = lock(firstId);
        Wallet second = lock(secondId);
        Wallet from = senderId.equals(first.getId()) ? first : second;
        Wallet to = receiverId.equals(first.getId()) ? first : second;

        // Check the balance AFTER locking, so the number we check is the real, current one.
        if (from.getBalance().compareTo(amount) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Insufficient balance");
        }

        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));

        WalletTransaction tx = new WalletTransaction();
        tx.setType(TransactionType.TRANSFER);
        tx.setFromWallet(from);
        tx.setToWallet(to);
        tx.setAmount(amount);
        tx.setNote(clean(request.note()));
        tx.setIdempotencyKey(key);
        transactions.save(tx);
        return toResponse(tx, from.getId());
    }

    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> history(String email, TransactionType type, int page, int size) {
        Wallet wallet = walletOf(email);
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        Page<WalletTransaction> result = type == null
                ? transactions.findForWallet(wallet, pageRequest)
                : transactions.findForWalletAndType(wallet, type, pageRequest);
        return new PageResponse<>(
                result.getContent().stream().map(t -> toResponse(t, wallet.getId())).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    // ---------- helpers ----------

    private Wallet walletOf(String email) {
        return wallets.findByUserEmail(email)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Wallet not found"));
    }

    private Long walletIdOf(String email) {
        return wallets.findIdByUserEmail(email)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Wallet not found"));
    }

    private Wallet lock(Long walletId) {
        return wallets.findByIdForUpdate(walletId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Wallet not found"));
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String clean(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }

    private TransactionResponse toResponse(WalletTransaction t, Long myWalletId) {
        boolean credit = t.getToWallet().getId().equals(myWalletId);
        String name;
        String email = null;
        if (t.getType() == TransactionType.TOPUP) {
            name = "Wallet top-up";
        } else {
            Wallet other = credit ? t.getFromWallet() : t.getToWallet();
            name = other.getUser().getName();
            email = other.getUser().getEmail();
        }
        return new TransactionResponse(t.getId(), t.getReference(), t.getType().name(),
                credit ? "CREDIT" : "DEBIT", name, email, t.getAmount(), t.getNote(), t.getCreatedAt());
    }
}
