package com.leaderboard.backend;

import jakarta.persistence.*;

/**
 * A photo attached to a match, stored in the database as a resized JPEG.
 * The id is a random UUID so photo URLs can't be guessed (boards can be
 * unlisted).
 */
@Entity
@Table(name = "match_photos", indexes = @Index(name = "idx_match_photos_match", columnList = "match_id"))
public class MatchPhoto {

    @Id
    @Column(length = 36)
    private String id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "match_id")
    private Match match;

    @Column(nullable = false, length = 20)
    private String contentType;

    private int width;

    private int height;

    private long createdAt;

    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] data;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Match getMatch() {
        return match;
    }

    public void setMatch(Match match) {
        this.match = match;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public int getWidth() {
        return width;
    }

    public void setWidth(int width) {
        this.width = width;
    }

    public int getHeight() {
        return height;
    }

    public void setHeight(int height) {
        this.height = height;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public byte[] getData() {
        return data;
    }

    public void setData(byte[] data) {
        this.data = data;
    }
}
