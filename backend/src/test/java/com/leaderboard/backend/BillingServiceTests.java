package com.leaderboard.backend;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class BillingServiceTests {

    private static final long NOW = 1_800_000_000L;

    private LeaderboardRepository boards;
    private FakeStripe stripe;
    private BillingService billing;
    private Leaderboard board;

    /** Records what would have been sent to Stripe. */
    static class FakeStripe implements StripeClient {
        Map<String, String> lastCheckout;
        String lastPortalCustomer;

        @Override
        public String createCheckoutSession(Map<String, String> params) {
            lastCheckout = new HashMap<>(params);
            return "https://checkout.stripe.test/session";
        }

        @Override
        public String createPortalSession(String customerId, String returnUrl) {
            lastPortalCustomer = customerId;
            return "https://billing.stripe.test/portal";
        }
    }

    @BeforeEach
    void setUp() {
        boards = mock(LeaderboardRepository.class);
        stripe = new FakeStripe();
        billing = new BillingService(BillingTestSettings.on(), stripe, boards,
                "https://leaderboards.example, https://other.example");
        board = new Leaderboard();
        board.setName("Office Pool");
        when(boards.findById("Office Pool")).thenReturn(Optional.of(board));
        when(boards.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private static String header(String payload, long timestamp, String secret) {
        byte[] sig = StripeSignature.sign(timestamp, payload.getBytes(StandardCharsets.UTF_8), secret);
        return "t=" + timestamp + ",v1=" + HexFormat.of().formatHex(sig);
    }

    private void deliver(String payload) {
        billing.handleWebhook(payload.getBytes(StandardCharsets.UTF_8),
                header(payload, NOW, BillingTestSettings.WEBHOOK_SECRET), NOW);
    }

    // ── Signatures ───────────────────────────────────────────────────────

    @Test
    void signaturesAreChecked() {
        byte[] body = "{\"type\":\"ping\"}".getBytes(StandardCharsets.UTF_8);
        String secret = BillingTestSettings.WEBHOOK_SECRET;
        assertTrue(StripeSignature.isValid(body, header("{\"type\":\"ping\"}", NOW, secret), secret, NOW));
        assertFalse(StripeSignature.isValid(body, header("{\"type\":\"pong\"}", NOW, secret), secret, NOW),
                "tampered body");
        assertFalse(StripeSignature.isValid(body, header("{\"type\":\"ping\"}", NOW, "whsec_other"), secret, NOW),
                "wrong secret");
        assertFalse(StripeSignature.isValid(body, header("{\"type\":\"ping\"}", NOW - 600, secret), secret, NOW),
                "replayed 10 minutes later");
        assertFalse(StripeSignature.isValid(body, null, secret, NOW));
        assertFalse(StripeSignature.isValid(body, "t=abc,v1=zz", secret, NOW));
        // Stripe may send several v1 signatures while secrets are rolled.
        String two = "t=" + NOW + ",v1=00ff," + header("{\"type\":\"ping\"}", NOW, secret).split(",")[1];
        assertTrue(StripeSignature.isValid(body, two, secret, NOW));
    }

    @Test
    void forgedWebhooksAreRejected() {
        String payload = "{\"type\":\"checkout.session.completed\",\"data\":{\"object\":{\"metadata\":{\"board\":\"Office Pool\"}}}}";
        ApiException ex = assertThrows(ApiException.class, () -> billing.handleWebhook(
                payload.getBytes(StandardCharsets.UTF_8), header(payload, NOW, "whsec_forged"), NOW));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertFalse(board.isPro());
    }

    // ── Webhooks ─────────────────────────────────────────────────────────

    @Test
    void completedCheckoutTurnsProOn() {
        deliver("""
                {"type":"checkout.session.completed","data":{"object":{
                  "customer":"cus_123","subscription":"sub_456","metadata":{"board":"Office Pool"}}}}""");
        assertTrue(board.isPro());
        assertEquals("cus_123", board.getStripeCustomerId());
        assertEquals("sub_456", board.getStripeSubscriptionId());
    }

    @Test
    void cancellingKeepsProUntilThePaidPeriodEnds() {
        board.setPlan("pro");
        board.setStripeSubscriptionId("sub_456");
        long periodEnd = System.currentTimeMillis() / 1000 + 86_400;
        // Newer Stripe API versions put the period end on the subscription item.
        deliver("""
                {"type":"customer.subscription.updated","data":{"object":{
                  "id":"sub_456","status":"active","cancel_at_period_end":true,"metadata":{"board":"Office Pool"},
                  "items":{"data":[{"current_period_end":%d}]}}}}""".formatted(periodEnd));
        assertTrue(board.isPro(), "still Pro until the end of the period");
        assertEquals(periodEnd * 1000, board.getProUntil());

        board.setProUntil(System.currentTimeMillis() - 1);
        assertFalse(board.isPro(), "and not after it");
    }

    @Test
    void resubscribingClearsTheEndDate() {
        board.setPlan("pro");
        board.setProUntil(System.currentTimeMillis() + 1000);
        deliver("""
                {"type":"customer.subscription.updated","data":{"object":{
                  "id":"sub_456","status":"active","cancel_at_period_end":false,"metadata":{"board":"Office Pool"}}}}""");
        assertNull(board.getProUntil());
    }

    @Test
    void endedSubscriptionsTurnProOff() {
        board.setPlan("pro");
        board.setStripeSubscriptionId("sub_456");
        when(boards.findByStripeSubscriptionId("sub_456")).thenReturn(Optional.of(board));
        // No metadata: found by subscription id instead.
        deliver("""
                {"type":"customer.subscription.deleted","data":{"object":{"id":"sub_456","status":"canceled"}}}""");
        assertFalse(board.isPro());
        assertNull(board.getStripeSubscriptionId());
    }

    @Test
    void unpaidSubscriptionsLoseProButPastDueKeepsIt() {
        board.setPlan("pro");
        deliver("""
                {"type":"customer.subscription.updated","data":{"object":{
                  "id":"sub_456","status":"past_due","metadata":{"board":"Office Pool"}}}}""");
        assertTrue(board.isPro(), "Stripe is still retrying the card");
        deliver("""
                {"type":"customer.subscription.updated","data":{"object":{
                  "id":"sub_456","status":"unpaid","metadata":{"board":"Office Pool"}}}}""");
        assertFalse(board.isPro());
    }

    @Test
    void otherEventsAndUnknownBoardsAreIgnored() {
        assertDoesNotThrow(() -> deliver("{\"type\":\"invoice.paid\",\"data\":{\"object\":{}}}"));
        assertDoesNotThrow(() -> deliver("""
                {"type":"checkout.session.completed","data":{"object":{"metadata":{"board":"Gone"}}}}"""));
        verify(boards, never()).save(any());
    }

    // ── Checkout and portal ──────────────────────────────────────────────

    @Test
    void checkoutIsForThisBoardAndReturnsToIt() {
        String url = billing.checkout(board, "year");
        assertEquals("https://checkout.stripe.test/session", url);
        Map<String, String> p = stripe.lastCheckout;
        assertEquals("subscription", p.get("mode"));
        assertEquals("price_year", p.get("line_items[0][price]"));
        assertEquals("Office Pool", p.get("metadata[board]"));
        assertEquals("Office Pool", p.get("subscription_data[metadata][board]"));
        assertEquals("https://leaderboards.example/leaderboard/Office%20Pool?pro=welcome", p.get("success_url"));
        assertEquals("https://leaderboards.example/leaderboard/Office%20Pool", p.get("cancel_url"));

        billing.checkout(board, "month");
        assertEquals("price_month", stripe.lastCheckout.get("line_items[0][price]"));
    }

    @Test
    void cantBuyProTwiceAndPortalNeedsASubscription() {
        board.setPlan("pro");
        assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> billing.checkout(board, "month")).getStatus());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> billing.portal(board)).getStatus());
        board.setStripeCustomerId("cus_123");
        assertEquals("https://billing.stripe.test/portal", billing.portal(board));
        assertEquals("cus_123", stripe.lastPortalCustomer);
    }

    @Test
    void nothingWorksWhileBillingIsSwitchedOff() {
        BillingService off = new BillingService(BillingTestSettings.off(), stripe, boards, "https://x.example");
        assertFalse(off.config().enabled());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> off.checkout(board, "month")).getStatus());
        // Even a board marked Pro gets no Pro features while it's off.
        board.setPlan("pro");
        assertFalse(new ProGate(BillingTestSettings.off()).isPro(board));
        assertNull(new ProGate(BillingTestSettings.off()).photoLimit(board), "no photo cap while off");
    }

    @Test
    void halfConfiguredBillingStaysOff() {
        BillingSettings missingKey = new BillingSettings(true, "", "whsec", "price_month", "", "a", "b");
        assertFalse(missingKey.enabled());
        assertTrue(BillingTestSettings.on().enabled());
    }
}
