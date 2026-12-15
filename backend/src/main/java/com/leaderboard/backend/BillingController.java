package com.leaderboard.backend;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Leaderboards Pro: price info, Stripe Checkout, the customer portal, and Stripe's webhook. */
@RestController
@RequestMapping("/api")
public class BillingController {

    private final BillingService billing;
    private final BoardAccess boardAccess;

    public BillingController(BillingService billing, BoardAccess boardAccess) {
        this.billing = billing;
        this.boardAccess = boardAccess;
    }

    /** Whether Pro is on, and the prices to show. */
    @GetMapping("/billing/config")
    public BillingService.Config config() {
        return billing.config();
    }

    public record CheckoutRequest(String interval) {
    }

    @PostMapping("/leaderboards/{name}/billing/checkout")
    public Map<String, String> checkout(
            @PathVariable String name,
            @RequestHeader("X-Leaderboard-Password") String password,
            @RequestBody(required = false) CheckoutRequest request) {
        Leaderboard board = boardAccess.requireWithPassword(name, password);
        return Map.of("url", billing.checkout(board, request == null ? null : request.interval()));
    }

    @PostMapping("/leaderboards/{name}/billing/portal")
    public Map<String, String> portal(
            @PathVariable String name,
            @RequestHeader("X-Leaderboard-Password") String password) {
        return Map.of("url", billing.portal(boardAccess.requireWithPassword(name, password)));
    }

    /** Called by Stripe (not browsers). The raw body is needed to check the signature. */
    @PostMapping("/billing/webhook")
    public ResponseEntity<Void> webhook(
            @RequestBody byte[] payload,
            @RequestHeader(value = "Stripe-Signature", required = false) String signature) {
        billing.handleWebhook(payload, signature, System.currentTimeMillis() / 1000);
        return ResponseEntity.ok().build();
    }
}
