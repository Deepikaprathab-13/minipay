package com.minipay.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Starts the whole app and checks login, security and the user -> wallet -> transfer flow through HTTP. */
@SpringBootTest(properties = {"app.seed-demo-data=false"})
@AutoConfigureMockMvc
class WalletApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private String register(String name, String email) throws Exception {
        String response = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", name, "email", email, "password", "Secret@123"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("token").asText();
    }

    private String uniqueEmail() {
        return "u" + UUID.randomUUID().toString().substring(0, 8) + "@test.dev";
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    void walletWithoutTokenIsUnauthorized() throws Exception {
        mvc.perform(get("/api/wallet")).andExpect(status().isUnauthorized());
    }

    @Test
    void newUserStartsWithEmptyWallet() throws Exception {
        String token = register("New User", uniqueEmail());

        String body = mvc.perform(get("/api/wallet").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertEquals(0, objectMapper.readTree(body).get("balance").decimalValue().signum());
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        String email = uniqueEmail();
        register("First", email);

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Second", "email", email, "password", "Secret@123"))))
                .andExpect(status().isConflict());
    }

    @Test
    void fullFlowTopUpTransferAndHistory() throws Exception {
        String aliceEmail = uniqueEmail();
        String bobEmail = uniqueEmail();
        String alice = register("Alice", aliceEmail);
        String bob = register("Bob", bobEmail);

        mvc.perform(post("/api/wallet/topup").header("Authorization", bearer(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("amount", 1000, "note", "start"))))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/wallet/transfer").header("Authorization", bearer(alice))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("toEmail", bobEmail, "amount", 300.25, "note", "rent"))))
                .andExpect(status().isCreated());

        JsonNode aliceWallet = objectMapper.readTree(mvc.perform(get("/api/wallet")
                        .header("Authorization", bearer(alice)))
                .andReturn().getResponse().getContentAsString());
        JsonNode bobWallet = objectMapper.readTree(mvc.perform(get("/api/wallet")
                        .header("Authorization", bearer(bob)))
                .andReturn().getResponse().getContentAsString());
        assertEquals(0, aliceWallet.get("balance").decimalValue().compareTo(new java.math.BigDecimal("699.75")));
        assertEquals(0, bobWallet.get("balance").decimalValue().compareTo(new java.math.BigDecimal("300.25")));

        JsonNode bobHistory = objectMapper.readTree(mvc.perform(get("/api/wallet/transactions")
                        .header("Authorization", bearer(bob)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(1, bobHistory.get("totalItems").asInt());
        assertEquals("CREDIT", bobHistory.get("items").get(0).get("direction").asText());
        assertEquals("Alice", bobHistory.get("items").get(0).get("counterpartyName").asText());

        JsonNode aliceHistory = objectMapper.readTree(mvc.perform(get("/api/wallet/transactions")
                        .header("Authorization", bearer(alice)))
                .andReturn().getResponse().getContentAsString());
        assertEquals(2, aliceHistory.get("totalItems").asInt());
    }

    @Test
    void insufficientBalanceReturnsBadRequest() throws Exception {
        String bobEmail = uniqueEmail();
        String alice = register("Alice", uniqueEmail());
        register("Bob", bobEmail);

        mvc.perform(post("/api/wallet/transfer").header("Authorization", bearer(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("toEmail", bobEmail, "amount", 50))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void negativeAmountIsRejectedByValidation() throws Exception {
        String bobEmail = uniqueEmail();
        String alice = register("Alice", uniqueEmail());
        register("Bob", bobEmail);

        mvc.perform(post("/api/wallet/transfer").header("Authorization", bearer(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("toEmail", bobEmail, "amount", -5))))
                .andExpect(status().isBadRequest());
    }
}
