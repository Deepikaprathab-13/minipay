package com.minipay.config;

import com.minipay.dto.Dtos.TopUpRequest;
import com.minipay.dto.Dtos.TransferRequest;
import com.minipay.model.Role;
import com.minipay.model.User;
import com.minipay.model.Wallet;
import com.minipay.repository.UserRepository;
import com.minipay.repository.WalletRepository;
import com.minipay.service.WalletService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/** Creates two demo users with some money and one transfer on first start (only when the database is empty). */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository users;
    private final WalletRepository wallets;
    private final WalletService walletService;
    private final PasswordEncoder encoder;
    private final boolean enabled;

    public DataSeeder(UserRepository users, WalletRepository wallets, WalletService walletService,
                      PasswordEncoder encoder, @Value("${app.seed-demo-data:true}") boolean enabled) {
        this.users = users;
        this.wallets = wallets;
        this.walletService = walletService;
        this.encoder = encoder;
        this.enabled = enabled;
    }

    @Override
    public void run(String... args) {
        if (!enabled || users.count() > 0) {
            return;
        }
        createUser("Alice Kumar", "alice@minipay.dev", "Alice@123");
        createUser("Bob Raj", "bob@minipay.dev", "Bob@123");

        // Use the real service, so the demo data goes through the same rules as everything else.
        walletService.topUp("alice@minipay.dev", new TopUpRequest(new BigDecimal("5000.00"), "Welcome balance"));
        walletService.topUp("bob@minipay.dev", new TopUpRequest(new BigDecimal("1000.00"), "Welcome balance"));
        walletService.transfer("alice@minipay.dev",
                new TransferRequest("bob@minipay.dev", new BigDecimal("250.00"), "Lunch"), "seed-lunch");

        log.info("Seeded demo data. alice@minipay.dev / Alice@123 | bob@minipay.dev / Bob@123");
    }

    private void createUser(String name, String email, String password) {
        User user = users.save(new User(name, email, encoder.encode(password), Role.USER));
        wallets.save(new Wallet(user));
    }
}
