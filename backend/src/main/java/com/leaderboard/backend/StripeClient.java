package com.leaderboard.backend;

import java.util.Map;

/** The two Stripe calls Pro needs. An interface so tests can stand in for Stripe. */
public interface StripeClient {

    /** Creates a Checkout Session (form parameters as Stripe documents them) and returns its URL. */
    String createCheckoutSession(Map<String, String> params);

    /** Creates a customer portal session (manage card, cancel) and returns its URL. */
    String createPortalSession(String customerId, String returnUrl);
}
