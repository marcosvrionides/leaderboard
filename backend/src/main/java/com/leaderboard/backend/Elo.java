package com.leaderboard.backend;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Elo ratings replayed from a board's match history. A direct port of
 * frontend/src/elo.js and the ranking in frontend/src/stats.js - keep the
 * two in step (EloTests checks the same numbers as the frontend).
 *
 * Everyone starts at 1000. Each match compares every pair of players (more
 * games won = win, equal = draw); a player's change is K times the average of
 * (actual - expected) over their opponents.
 */
public final class Elo {

    public static final double STARTING_RATING = 1000;
    public static final double K_FACTOR = 32;

    private Elo() {
    }

    public record Standing(String player, double rating, int matchWins, int gameWins, int played) {
        public long roundedRating() {
            return Math.round(rating);
        }
    }

    public static double expectedScore(double rating, double opponentRating) {
        return 1 / (1 + Math.pow(10, (opponentRating - rating) / 400));
    }

    /** Standings for the given matches, best first: Elo, then match wins, then name. */
    public static List<Standing> standings(List<Match> matches) {
        return standings(matches, RankBy.ELO);
    }

    /**
     * Standings ordered by the board's ranking. Ties fall back to the other
     * measures and then the name:
     * Elo: Elo, match wins. Match wins: match wins, game wins, Elo.
     * Game wins: game wins, match wins, Elo.
     */
    public static List<Standing> standings(List<Match> matches, RankBy rankBy) {
        Map<String, String> spelling = PlayerNames.canonicalSpellings(
                matches.stream().flatMap(m -> m.getParticipants().stream()).toList());
        List<Match> ordered = new ArrayList<>(matches);
        ordered.sort(Comparator.comparingLong(Match::getTimestamp)
                .thenComparing(m -> m.getId() == null ? 0L : m.getId()));

        Map<String, Double> ratings = new HashMap<>();
        Map<String, int[]> counts = new HashMap<>(); // name -> {matchWins, played, gameWins}

        for (Match match : ordered) {
            List<MatchParticipant> ps = match.getParticipants();
            List<String> names = ps.stream().map(p -> spelling.get(PlayerNames.key(p.getPlayerName()))).toList();
            Map<String, Double> changes = new HashMap<>();

            for (int i = 0; i < ps.size(); i++) {
                double total = 0;
                int opponents = 0;
                for (int j = 0; j < ps.size(); j++) {
                    if (names.get(j).equals(names.get(i))) {
                        continue;
                    }
                    int mine = ps.get(i).getGamesWon();
                    int theirs = ps.get(j).getGamesWon();
                    double actual = mine > theirs ? 1 : mine == theirs ? 0.5 : 0;
                    total += actual - expectedScore(
                            ratings.getOrDefault(names.get(i), STARTING_RATING),
                            ratings.getOrDefault(names.get(j), STARTING_RATING));
                    opponents++;
                }
                if (opponents > 0) {
                    changes.merge(names.get(i), K_FACTOR * total / opponents, Double::sum);
                }
            }
            changes.forEach((name, change) ->
                    ratings.put(name, ratings.getOrDefault(name, STARTING_RATING) + change));

            int top = ps.stream().mapToInt(MatchParticipant::getGamesWon).max().orElse(0);
            long topCount = ps.stream().filter(p -> p.getGamesWon() == top).count();
            for (int i = 0; i < ps.size(); i++) {
                int[] c = counts.computeIfAbsent(names.get(i), k -> new int[3]);
                c[1]++;
                c[2] += ps.get(i).getGamesWon();
                if (topCount == 1 && ps.get(i).getGamesWon() == top) {
                    c[0]++;
                }
            }
        }

        List<Standing> result = new ArrayList<>();
        counts.forEach((name, c) -> result.add(
                new Standing(name, ratings.getOrDefault(name, STARTING_RATING), c[0], c[2], c[1])));
        result.sort(order(rankBy));
        return result;
    }

    private static Comparator<Standing> order(RankBy rankBy) {
        Comparator<Standing> elo = Comparator.comparingLong(Standing::roundedRating).reversed();
        Comparator<Standing> matchWins = Comparator.comparingInt(Standing::matchWins).reversed();
        Comparator<Standing> gameWins = Comparator.comparingInt(Standing::gameWins).reversed();
        Comparator<Standing> order = switch (rankBy) {
            case ELO -> elo.thenComparing(matchWins);
            case MATCH_WINS -> matchWins.thenComparing(gameWins).thenComparing(elo);
            case GAME_WINS -> gameWins.thenComparing(matchWins).thenComparing(elo);
        };
        return order.thenComparing(Standing::player);
    }
}
