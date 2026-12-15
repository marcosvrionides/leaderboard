package com.leaderboard.backend;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Decides which boards can use Pro features. Nothing is Pro while billing is switched off. */
@Component
public class ProGate {

    /** Photos a board can hold: free boards are capped once Pro exists, so storage stays affordable. */
    public static final long FREE_PHOTO_LIMIT = 100;
    public static final long PRO_PHOTO_LIMIT = 2000;

    private final BillingSettings settings;

    public ProGate(BillingSettings settings) {
        this.settings = settings;
    }

    public boolean billingEnabled() {
        return settings.enabled();
    }

    public boolean isPro(Leaderboard board) {
        return settings.enabled() && board.isPro();
    }

    public void requirePro(Leaderboard board) {
        if (!isPro(board)) {
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "That's a Leaderboards Pro feature.");
        }
    }

    /** Null means no board-wide cap (billing is off, so nothing changes for anyone). */
    public Long photoLimit(Leaderboard board) {
        if (!settings.enabled()) {
            return null;
        }
        return board.isPro() ? PRO_PHOTO_LIMIT : FREE_PHOTO_LIMIT;
    }
}
