package com.leaderboard.backend;

/** Photo details without the image bytes, for building the feed. */
public record PhotoInfo(String id, Long matchId, int width, int height, long createdAt) {
}
