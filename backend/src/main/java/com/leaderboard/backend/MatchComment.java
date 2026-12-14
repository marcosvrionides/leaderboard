package com.leaderboard.backend;

import jakarta.persistence.*;

/** A comment on a match. There are no accounts, so the author is a name the commenter typed. */
@Entity
@Table(name = "match_comments", indexes = @Index(name = "idx_match_comments_match", columnList = "match_id"))
public class MatchComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "match_id")
    private Match match;

    @Column(nullable = false, length = 40)
    private String author;

    @Column(nullable = false, length = 500)
    private String body;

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

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }
}
