package com.leaderboard.backend;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Verifies Stripe's webhook signatures, so nobody can fake a "payment
 * succeeded" message. The Stripe-Signature header looks like
 * {@code t=1700000000,v1=<hex>[,v1=<hex>...]}; each v1 is
 * HMAC-SHA256(webhook secret, "{t}.{raw body}").
 */
public final class StripeSignature {

    /** Reject messages signed more than five minutes away from now (replays). */
    public static final long TOLERANCE_SECONDS = 300;

    private StripeSignature() {
    }

    public static boolean isValid(byte[] payload, String header, String secret, long nowSeconds) {
        if (header == null || secret == null || secret.isBlank()) {
            return false;
        }
        Long timestamp = null;
        java.util.List<String> signatures = new java.util.ArrayList<>();
        for (String part : header.split(",")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length != 2) {
                continue;
            }
            if (kv[0].equals("t")) {
                try {
                    timestamp = Long.parseLong(kv[1]);
                } catch (NumberFormatException e) {
                    return false;
                }
            } else if (kv[0].equals("v1")) {
                signatures.add(kv[1]);
            }
        }
        if (timestamp == null || signatures.isEmpty() || Math.abs(nowSeconds - timestamp) > TOLERANCE_SECONDS) {
            return false;
        }
        byte[] expected = sign(timestamp, payload, secret);
        for (String candidate : signatures) {
            try {
                if (MessageDigest.isEqual(expected, HexFormat.of().parseHex(candidate))) {
                    return true;
                }
            } catch (IllegalArgumentException ignored) {
                // Not hex: not a match.
            }
        }
        return false;
    }

    /** HMAC-SHA256 of "{timestamp}.{payload}" (also used by tests to make valid headers). */
    public static byte[] sign(long timestamp, byte[] payload, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            return mac.doFinal(payload);
        } catch (Exception e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }
}
