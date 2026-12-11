package com.leaderboard.backend;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;

/**
 * How a board orders its standings. Mirrors RANK_BY in frontend/src/stats.js.
 * In the API each option is its camelCase id ("elo", "matchWins", "gameWins").
 */
public enum RankBy {
    ELO("elo"),
    MATCH_WINS("matchWins"),
    GAME_WINS("gameWins");

    private final String id;

    RankBy(String id) {
        this.id = id;
    }

    @JsonValue
    public String id() {
        return id;
    }

    /** The option with this id, or null if there isn't one (rejected by validation). */
    @JsonCreator
    public static RankBy fromId(String id) {
        return Arrays.stream(values()).filter(r -> r.id.equals(id)).findFirst().orElse(null);
    }
}
