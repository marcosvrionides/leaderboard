package com.leaderboard.backend;

/**
 * A single board's settings, as the board page needs them (no password).
 * {@code pro} is only ever true while Leaderboards Pro is switched on; the
 * branding fields are only filled in for Pro boards.
 */
public record BoardDetails(String name, int currentSeason, Long currentSeasonStartedAt, boolean unlisted,
                           RankBy rankBy, boolean pro, Long proUntil, boolean hasSubscription,
                           String accent, Long logoVersion) {

    public static BoardDetails of(Leaderboard board, ProGate pro) {
        boolean isPro = pro.isPro(board);
        return new BoardDetails(board.getName(), board.getCurrentSeason(), board.getCurrentSeasonStartedAt(),
                board.isUnlisted(), board.getRankBy(),
                isPro,
                isPro ? board.getProUntil() : null,
                pro.billingEnabled() && board.getStripeCustomerId() != null,
                isPro ? board.getAccent() : null,
                isPro ? board.getLogoUpdatedAt() : null);
    }
}
