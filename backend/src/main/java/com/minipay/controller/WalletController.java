package com.minipay.controller;

import com.minipay.dto.Dtos.PageResponse;
import com.minipay.dto.Dtos.TopUpRequest;
import com.minipay.dto.Dtos.TransactionResponse;
import com.minipay.dto.Dtos.TransferRequest;
import com.minipay.dto.Dtos.WalletResponse;
import com.minipay.model.TransactionType;
import com.minipay.service.WalletService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Every endpoint works only on the logged-in user's own wallet (the email comes from the JWT, never from the request). */
@RestController
@RequestMapping("/api/wallet")
@SecurityRequirement(name = "bearerAuth")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping
    public WalletResponse me(Authentication auth) {
        return walletService.getWallet(auth.getName());
    }

    @PostMapping("/topup")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse topUp(Authentication auth, @Valid @RequestBody TopUpRequest request) {
        return walletService.topUp(auth.getName(), request);
    }

    /** Send an "Idempotency-Key" header (any unique text). If the same key is sent twice, money moves only once. */
    @PostMapping("/transfer")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse transfer(Authentication auth,
                                        @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                        @Valid @RequestBody TransferRequest request) {
        return walletService.transfer(auth.getName(), request, idempotencyKey);
    }

    @GetMapping("/transactions")
    public PageResponse<TransactionResponse> transactions(Authentication auth,
                                                          @RequestParam(required = false) TransactionType type,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "10") int size) {
        return walletService.history(auth.getName(), type, page, size);
    }
}
