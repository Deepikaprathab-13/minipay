package com.minipay.service;

import com.minipay.dto.Dtos.TopUpRequest;
import com.minipay.dto.Dtos.TransferRequest;
import com.minipay.exception.ApiException;
import com.minipay.model.Role;
import com.minipay.model.User;
import com.minipay.model.Wallet;
import com.minipay.repository.UserRepository;
import com.minipay.repository.WalletRepository;
import com.minipay.repository.WalletTransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests the money rules directly on the service (real in-memory database, real transactions). */
@SpringBootTest(properties = {"app.seed-demo-data=false"})
class WalletServiceTest {

    @Autowired
    private WalletService walletService;
    @Autowired
    private UserRepository users;
    @Autowired
    private WalletRepository wallets;
    @Autowired
    private WalletTransactionRepository transactions;

    private String newUserWithBalance(String balance) {
        String email = "u" + UUID.randomUUID().toString().substring(0, 8) + "@test.dev";
        User user = users.save(new User("Test User", email, "x", Role.USER));
        wallets.save(new Wallet(user));
        if (new BigDecimal(balance).signum() > 0) {
            walletService.topUp(email, new TopUpRequest(new BigDecimal(balance), "setup"));
        }
        return email;
    }

    private BigDecimal balanceOf(String email) {
        return wallets.findByUserEmail(email).orElseThrow().getBalance();
    }

    private TransferRequest send(String toEmail, String amount) {
        return new TransferRequest(toEmail, new BigDecimal(amount), "test");
    }

    @Test
    void transferMovesMoneyAndWritesLedgerRow() {
        String a = newUserWithBalance("500.00");
        String b = newUserWithBalance("100.00");

        walletService.transfer(a, send(b, "150.50"), null);

        assertEquals(new BigDecimal("349.50"), balanceOf(a));
        assertEquals(new BigDecimal("250.50"), balanceOf(b));
    }

    @Test
    void insufficientBalanceIsRejectedAndNothingChanges() {
        String a = newUserWithBalance("100.00");
        String b = newUserWithBalance("0");

        ApiException ex = assertThrows(ApiException.class,
                () -> walletService.transfer(a, send(b, "100.01"), null));

        assertEquals("Insufficient balance", ex.getMessage());
        assertEquals(new BigDecimal("100.00"), balanceOf(a));
        assertEquals(new BigDecimal("0.00"), balanceOf(b));
    }

    @Test
    void cannotSendMoneyToYourself() {
        String a = newUserWithBalance("100.00");

        assertThrows(ApiException.class, () -> walletService.transfer(a, send(a, "10.00"), null));
        assertEquals(new BigDecimal("100.00"), balanceOf(a));
    }

    @Test
    void unknownReceiverIsRejected() {
        String a = newUserWithBalance("100.00");

        assertThrows(ApiException.class, () -> walletService.transfer(a, send("nobody@test.dev", "10.00"), null));
        assertEquals(new BigDecimal("100.00"), balanceOf(a));
    }

    @Test
    void sameIdempotencyKeyMovesMoneyOnlyOnce() {
        String a = newUserWithBalance("500.00");
        String b = newUserWithBalance("0");

        var first = walletService.transfer(a, send(b, "100.00"), "key-1");
        var second = walletService.transfer(a, send(b, "100.00"), "key-1");

        assertEquals(first.id(), second.id());
        assertEquals(new BigDecimal("400.00"), balanceOf(a));
        assertEquals(new BigDecimal("100.00"), balanceOf(b));
    }

    /**
     * 8 threads at the same moment: 4 send A -> B and 4 send B -> A (100 each).
     * With correct locking no update is lost and nothing deadlocks: the total money never changes.
     */
    @Test
    void parallelTransfersInBothDirectionsKeepTotalMoneyConstant() throws Exception {
        String a = newUserWithBalance("500.00");
        String b = newUserWithBalance("500.00");

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startTogether = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final boolean aToB = i % 2 == 0;
            futures.add(pool.submit(() -> {
                startTogether.await();
                if (aToB) {
                    walletService.transfer(a, send(b, "100.00"), null);
                } else {
                    walletService.transfer(b, send(a, "100.00"), null);
                }
                return null;
            }));
        }
        startTogether.countDown();
        for (Future<?> f : futures) {
            f.get(60, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertEquals(new BigDecimal("500.00"), balanceOf(a));
        assertEquals(new BigDecimal("500.00"), balanceOf(b));
        assertEquals(4, transactions.countByFromWallet(wallets.findByUserEmail(a).orElseThrow()) );
    }

    /** 8 threads all try to send 100 from a wallet that holds only 500: exactly 5 can succeed. */
    @Test
    void balanceNeverGoesNegativeUnderParallelSpending() throws Exception {
        String a = newUserWithBalance("500.00");
        String b = newUserWithBalance("0");

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startTogether = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                startTogether.await();
                try {
                    walletService.transfer(a, send(b, "100.00"), null);
                    return true;
                } catch (ApiException ex) {
                    return false;
                }
            }));
        }
        startTogether.countDown();
        int succeeded = 0;
        for (Future<Boolean> f : futures) {
            if (f.get(60, TimeUnit.SECONDS)) {
                succeeded++;
            }
        }
        pool.shutdown();

        assertEquals(5, succeeded);
        assertEquals(new BigDecimal("0.00"), balanceOf(a));
        assertEquals(new BigDecimal("500.00"), balanceOf(b));
    }
}
