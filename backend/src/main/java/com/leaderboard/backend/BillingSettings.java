package com.leaderboard.backend;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Leaderboards Pro settings, from environment variables (Railway):
 *
 * <pre>
 *   APP_BILLING_ENABLED=true            switch Pro on (default: off)
 *   STRIPE_SECRET_KEY=sk_live_...       Stripe API key
 *   STRIPE_WEBHOOK_SECRET=whsec_...     signing secret of the webhook endpoint
 *   STRIPE_PRICE_MONTHLY=price_...      Stripe price for the monthly plan
 *   STRIPE_PRICE_YEARLY=price_...       Stripe price for the yearly plan
 *   APP_BILLING_LABEL_MONTHLY / _YEARLY optional display text, e.g. "£3.99 a month"
 * </pre>
 *
 * Pro is only on when the switch is on AND the keys are present, so a
 * half-finished setup can never show users a broken upgrade button.
 */
@Component
public class BillingSettings {

    private final boolean switchedOn;
    private final String secretKey;
    private final String webhookSecret;
    private final String priceMonthly;
    private final String priceYearly;
    private final String labelMonthly;
    private final String labelYearly;

    public BillingSettings(
            @Value("${app.billing.enabled:false}") boolean switchedOn,
            @Value("${stripe.secret-key:}") String secretKey,
            @Value("${stripe.webhook-secret:}") String webhookSecret,
            @Value("${stripe.price-monthly:}") String priceMonthly,
            @Value("${stripe.price-yearly:}") String priceYearly,
            @Value("${app.billing.label-monthly:£3.99 a month}") String labelMonthly,
            @Value("${app.billing.label-yearly:£29 a year}") String labelYearly) {
        this.switchedOn = switchedOn;
        this.secretKey = secretKey;
        this.webhookSecret = webhookSecret;
        this.priceMonthly = priceMonthly;
        this.priceYearly = priceYearly;
        this.labelMonthly = labelMonthly;
        this.labelYearly = labelYearly;
    }

    public boolean enabled() {
        return switchedOn && !secretKey.isBlank() && !webhookSecret.isBlank()
                && (!priceMonthly.isBlank() || !priceYearly.isBlank());
    }

    public String secretKey() {
        return secretKey;
    }

    public String webhookSecret() {
        return webhookSecret;
    }

    public String priceMonthly() {
        return priceMonthly;
    }

    public String priceYearly() {
        return priceYearly;
    }

    public String labelMonthly() {
        return labelMonthly;
    }

    public String labelYearly() {
        return labelYearly;
    }
}
