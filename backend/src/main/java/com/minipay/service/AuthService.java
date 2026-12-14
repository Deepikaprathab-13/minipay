package com.minipay.service;

import com.minipay.dto.Dtos.AuthResponse;
import com.minipay.dto.Dtos.LoginRequest;
import com.minipay.dto.Dtos.RegisterRequest;
import com.minipay.exception.ApiException;
import com.minipay.model.Role;
import com.minipay.model.User;
import com.minipay.model.Wallet;
import com.minipay.repository.UserRepository;
import com.minipay.repository.WalletRepository;
import com.minipay.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final WalletRepository wallets;
    private final PasswordEncoder encoder;
    private final JwtService jwtService;

    public AuthService(UserRepository users, WalletRepository wallets, PasswordEncoder encoder, JwtService jwtService) {
        this.users = users;
        this.wallets = wallets;
        this.encoder = encoder;
        this.jwtService = jwtService;
    }

    /** Sign up: creates the user and an empty wallet together (one transaction). */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "This email is already registered");
        }
        User user = users.save(new User(request.name().trim(), email,
                encoder.encode(request.password()), Role.USER));
        wallets.save(new Wallet(user));
        return toResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        User user = users.findByEmail(email)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!encoder.matches(request.password(), user.getPassword())) {
            // same message for both cases, so attackers cannot find out which emails exist
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        return toResponse(user);
    }

    private AuthResponse toResponse(User user) {
        String token = jwtService.generateToken(user.getEmail(), user.getRole().name());
        return new AuthResponse(token, user.getName(), user.getEmail(), user.getRole().name());
    }
}
