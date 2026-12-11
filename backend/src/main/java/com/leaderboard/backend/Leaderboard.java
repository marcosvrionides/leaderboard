package com.leaderboard.backend;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "leaderboards")
public class Leaderboard {

    @Id
    @NotBlank(message = "Leaderboard name is required")
    @Size(max = 100, message = "Leaderboard name must be 100 characters or fewer")
    private String name;

    // Write-only: accepted on the way in (create requests) but never
    // serialized back out in API responses, so it can't leak via GET /api/leaderboards.
    @NotBlank(message = "Password is required")
    @Size(min = 4, message = "Password must be at least 4 characters")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    // Seasons. Nullable so the columns can be added to an existing database;
    // null means the board is still on season 1. Read-only in the API: a new
    // season is started with POST /api/leaderboards/{name}/seasons.
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Integer currentSeason;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long currentSeasonStartedAt;

    // Unlisted boards are left out of the public list; anyone with the link
    // can still view them. Nullable for existing rows (null = listed).
    private Boolean unlisted;

    // How the standings are ordered. Nullable for existing rows (null = Elo).
    // Read-only in the API: changed with PUT /api/leaderboards/{name}/ranking.
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Enumerated(EnumType.STRING)
    private RankBy rankBy;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public int getCurrentSeason() {
        return currentSeason == null ? 1 : currentSeason;
    }

    public void setCurrentSeason(Integer currentSeason) {
        this.currentSeason = currentSeason;
    }

    public boolean isUnlisted() {
        return Boolean.TRUE.equals(unlisted);
    }

    public void setUnlisted(Boolean unlisted) {
        this.unlisted = unlisted;
    }

    public RankBy getRankBy() {
        return rankBy == null ? RankBy.ELO : rankBy;
    }

    public void setRankBy(RankBy rankBy) {
        this.rankBy = rankBy;
    }

    public Long getCurrentSeasonStartedAt() {
        return currentSeasonStartedAt;
    }

    public void setCurrentSeasonStartedAt(Long currentSeasonStartedAt) {
        this.currentSeasonStartedAt = currentSeasonStartedAt;
    }
}
