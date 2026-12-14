package com.minipay.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Request / response objects. Entities are never returned directly,
 * so password hashes and internal fields cannot leak through the API.
 */
public final class Dtos {

    private Dtos() {
    }

    public record RegisterRequest(
            @NotBlank String name,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 6, message = "Password must be at least 6 characters") String password) {
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password) {
    }

    public record AuthResponse(String token, String name, String email, String role) {
    }

    public record WalletResponse(String name, String email, BigDecimal balance) {
    }

    public record TopUpRequest(
            @NotNull(message = "Amount is required")
            @DecimalMin(value = "1.00", message = "Minimum amount is 1.00")
            @Digits(integer = 7, fraction = 2, message = "Amount can have at most 2 decimal places")
            BigDecimal amount,
            @Size(max = 100) String note) {
    }

    public record TransferRequest(
            @NotBlank(message = "Receiver email is required") @Email String toEmail,
            @NotNull(message = "Amount is required")
            @DecimalMin(value = "1.00", message = "Minimum amount is 1.00")
            @Digits(integer = 7, fraction = 2, message = "Amount can have at most 2 decimal places")
            BigDecimal amount,
            @Size(max = 100) String note) {
    }

    /** direction is CREDIT (money came in) or DEBIT (money went out), from the viewpoint of the logged-in user. */
    public record TransactionResponse(
            Long id,
            String reference,
            String type,
            String direction,
            String counterpartyName,
            String counterpartyEmail,
            BigDecimal amount,
            String note,
            Instant createdAt) {
    }

    public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {
    }
}
