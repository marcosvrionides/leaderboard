package com.leaderboard.backend;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Leaderboards Pro: a subscription per board, paid through Stripe.
 * Checkout and the customer portal are Stripe-hosted pages; Stripe's
 * webhooks tell us when a board gains or loses Pro.
 */
@Service
public class BillingService {

    private static final Logger log = LoggerFactory.getLogger(BillingService.class);
    /** Subscription states in which the board keeps Pro (past_due: Stripe is retrying the card). */
    private static final Set<String> ACTIVE = Set.of("active", "trialing", "past_due");

    private final BillingSettings settings;
    private final StripeClient stripe;
    private final LeaderboardRepository boards;
    private final String frontendOrigin;
    private final ObjectMapper json = JsonMapper.builder().build();

    public BillingService(BillingSettings settings, StripeClient stripe, LeaderboardRepository boards,
                          @Value("${app.cors.allowed-origins:http://localhost:3000}") String allowedOrigins) {
        this.settings = settings;
        this.stripe = stripe;
        this.boards = boards;
        // The first configured site is the main one (e.g. the custom domain).
        this.frontendOrigin = allowedOrigins.split("\\s*,\\s*")[0].replaceAll("/+$", "");
    }

    public record Config(boolean enabled, String monthly, String yearly) {
    }

    public Config config() {
        if (!settings.enabled()) {
            return new Config(false, null, null);
        }
        return new Config(true,
                settings.priceMonthly().isBlank() ? null : settings.labelMonthly(),
                settings.priceYearly().isBlank() ? null : settings.labelYearly());
    }

    private void requireEnabled() {
        if (!settings.enabled()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Leaderboards Pro isn't available yet.");
        }
    }

    private String boardUrl(Leaderboard board) {
        return frontendOrigin + "/leaderboard/" + UriUtils.encodePathSegment(board.getName(), StandardCharsets.UTF_8);
    }

    /** Starts a Stripe Checkout for this board and returns the URL to send the person to. */
    public String checkout(Leaderboard board, String interval) {
        requireEnabled();
        if (board.isPro()) {
            throw new ApiException(HttpStatus.CONFLICT, "This board already has Pro.");
        }
        String price = "year".equals(interval) && !settings.priceYearly().isBlank()
                ? settings.priceYearly()
                : !settings.priceMonthly().isBlank() ? settings.priceMonthly() : settings.priceYearly();

        Map<String, String> params = new LinkedHashMap<>();
        params.put("mode", "subscription");
        params.put("line_items[0][price]", price);
        params.put("line_items[0][quantity]", "1");
        params.put("success_url", boardUrl(board) + "?pro=welcome");
        params.put("cancel_url", boardUrl(board));
        params.put("allow_promotion_codes", "true");
        // Which board this is for, on both the session and the subscription.
        params.put("metadata[board]", board.getName());
        params.put("subscription_data[metadata][board]", board.getName());
        if (board.getStripeCustomerId() != null) {
            params.put("customer", board.getStripeCustomerId());
        }
        return stripe.createCheckoutSession(params);
    }

    /** Stripe's page for changing the card or cancelling. */
    public String portal(Leaderboard board) {
        requireEnabled();
        if (board.getStripeCustomerId() == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "This board doesn't have a subscription.");
        }
        return stripe.createPortalSession(board.getStripeCustomerId(), boardUrl(board));
    }

    /** Handles a webhook from Stripe. Unknown events are ignored; repeats are harmless. */
    @Transactional
    public void handleWebhook(byte[] payload, String signatureHeader, long nowSeconds) {
        if (!StripeSignature.isValid(payload, signatureHeader, settings.webhookSecret(), nowSeconds)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid signature.");
        }
        JsonNode event = json.readTree(payload);
        String type = event.path("type").asString();
        JsonNode object = event.path("data").path("object");
        switch (type) {
            case "checkout.session.completed" -> onCheckoutCompleted(object);
            case "customer.subscription.created", "customer.subscription.updated" -> onSubscriptionChanged(object);
            case "customer.subscription.deleted" -> onSubscriptionDeleted(object);
            default -> log.debug("Ignoring Stripe event {}", type);
        }
    }

    private void onCheckoutCompleted(JsonNode session) {
        findBoard(session.path("metadata").path("board").asString(), session.path("subscription").asString())
                .ifPresentOrElse(board -> {
                    board.setStripeCustomerId(text(session.path("customer")));
                    board.setStripeSubscriptionId(text(session.path("subscription")));
                    board.setPlan("pro");
                    board.setProUntil(null);
                    boards.save(board);
                    log.info("Board '{}' upgraded to Pro.", board.getName());
                }, () -> log.warn("Checkout completed for an unknown board."));
    }

    private void onSubscriptionChanged(JsonNode sub) {
        findBoard(sub.path("metadata").path("board").asString(), sub.path("id").asString()).ifPresent(board -> {
            String status = sub.path("status").asString();
            board.setStripeSubscriptionId(text(sub.path("id")));
            if (board.getStripeCustomerId() == null) {
                board.setStripeCustomerId(text(sub.path("customer")));
            }
            if (ACTIVE.contains(status)) {
                board.setPlan("pro");
                // Cancelled but paid up: Pro until the end of the period.
                board.setProUntil(sub.path("cancel_at_period_end").asBoolean(false) ? periodEndMillis(sub) : null);
            } else {
                board.setPlan(null);
                board.setProUntil(null);
            }
            boards.save(board);
        });
    }

    private void onSubscriptionDeleted(JsonNode sub) {
        findBoard(sub.path("metadata").path("board").asString(), sub.path("id").asString()).ifPresent(board -> {
            board.setPlan(null);
            board.setProUntil(null);
            board.setStripeSubscriptionId(null);
            boards.save(board);
            log.info("Board '{}' Pro subscription ended.", board.getName());
        });
    }

    private Optional<Leaderboard> findBoard(String boardName, String subscriptionId) {
        if (boardName != null && !boardName.isBlank()) {
            Optional<Leaderboard> byName = boards.findById(boardName);
            if (byName.isPresent()) {
                return byName;
            }
        }
        if (subscriptionId != null && !subscriptionId.isBlank()) {
            return boards.findByStripeSubscriptionId(subscriptionId);
        }
        return Optional.empty();
    }

    /** current_period_end moved onto subscription items in newer Stripe API versions; read either. */
    private static Long periodEndMillis(JsonNode sub) {
        long seconds = sub.path("current_period_end").asLong(0);
        if (seconds == 0) {
            seconds = sub.path("items").path("data").path(0).path("current_period_end").asLong(0);
        }
        return seconds == 0 ? null : seconds * 1000;
    }

    private static String text(JsonNode node) {
        String s = node.isMissingNode() || node.isNull() ? null : node.asString();
        return s == null || s.isBlank() ? null : s;
    }
}
