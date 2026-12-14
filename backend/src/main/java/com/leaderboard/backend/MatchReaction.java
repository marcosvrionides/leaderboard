package com.leaderboard.backend;

import jakarta.persistence.*;

/**
 * An emoji reaction on a match. Anyone viewing can react, so each browser
 * gets a random device id (kept in its local storage) and can add each
 * emoji once per match; reacting again removes it.
 */
@Entity
@Table(name = "match_reactions",
        uniqueConstraints = @UniqueConstraint(columnNames = {"match_id", "emoji", "device_id"}),
        indexes = @Index(name = "idx_match_reactions_match", columnList = "match_id"))
public class MatchReaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "match_id")
    private Match match;

    @Column(nullable = false, length = 16)
    private String emoji;

    @Column(name = "device_id", nullable = false, length = 64)
    private String deviceId;

    private long createdAt;

    public Long getId() {
        return id;
    }

    public Match getMatch() {
        return match;
    }

    public void setMatch(Match match) {
        this.match = match;
    }

    public String getEmoji() {
        return emoji;
    }

    public void setEmoji(String emoji) {
        this.emoji = emoji;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }
}
