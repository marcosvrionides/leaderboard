package com.leaderboard.backend;

/** BillingSettings for tests. */
final class BillingTestSettings {

    static final String WEBHOOK_SECRET = "whsec_test_secret";

    private BillingTestSettings() {
    }

    static BillingSettings off() {
        return new BillingSettings(false, "", "", "", "", "£3.99 a month", "£29 a year");
    }

    static BillingSettings on() {
        return new BillingSettings(true, "sk_test_x", WEBHOOK_SECRET, "price_month", "price_year",
                "£3.99 a month", "£29 a year");
    }
}
