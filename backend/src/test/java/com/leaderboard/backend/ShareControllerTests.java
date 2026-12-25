package com.leaderboard.backend;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ShareControllerTests {

    private LeaderboardRepository leaderboards;
    private MatchRepository matches;
    private ShareController controller;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        leaderboards = mock(LeaderboardRepository.class);
        matches = mock(MatchRepository.class);
        controller = new ShareController(leaderboards, matches, "https://scores.example, http://localhost:3000/");
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    private static Leaderboard board(String name) {
        Leaderboard board = new Leaderboard();
        board.setName(name);
        return board;
    }

    @Test
    void laterSeasonsAreNamedInThePreview() {
        Leaderboard board = board("Pool");
        board.setCurrentSeason(2);
        Match old = match("A", 3, "B", 0);
        Match current = match("B", 3, "A", 1);
        current.setSeason(2);
        BoardSummary s = BoardSummary.of(board, List.of(old, current));
        assertEquals("Season 2: B leads with 1016 Elo · 1 match · 2 players", ShareController.describe(s));
    }

    @Test
    void previewDescribesTheLeaderByTheBoardsRanking() {
        Leaderboard board = board("Backgammon");
        // B wins more matches; A has the higher Elo after beating B in the last game.
        Match m1 = match("B", 3, "A", 0);
        Match m2 = match("B", 3, "A", 1);
        Match m3 = match("A", 3, "B", 0);
        m1.setTimestamp(1);
        m2.setTimestamp(2);
        m3.setTimestamp(3);
        List<Match> games = List.of(m1, m2, m3);

        board.setRankBy(RankBy.MATCH_WINS);
        assertEquals("B leads with 2 wins · 3 matches · 2 players",
                ShareController.describe(BoardSummary.of(board, games)));

        board.setRankBy(RankBy.GAME_WINS);
        assertEquals("B leads with 6 games · 3 matches · 2 players",
                ShareController.describe(BoardSummary.of(board, games)));
    }

    private static Match match(String a, int sa, String b, int sb) {
        Match m = new Match();
        m.setId(1L);
        m.setTimestamp(1);
        MatchParticipant pa = new MatchParticipant();
        pa.setPlayerName(a);
        pa.setGamesWon(sa);
        MatchParticipant pb = new MatchParticipant();
        pb.setPlayerName(b);
        pb.setGamesWon(sb);
        m.setParticipants(List.of(pa, pb));
        return m;
    }

    @Test
    void onlyConfiguredOriginsAreRedirectedTo() {
        assertEquals("http://localhost:3000", controller.frontendOrigin("http://localhost:3000"));
        assertEquals("https://scores.example", controller.frontendOrigin("https://evil.example"));
        assertEquals("https://scores.example", controller.frontendOrigin(null));
    }

    @Test
    void sharePageDescribesTheBoardAndRedirects() throws Exception {
        when(leaderboards.findById("Office Pool")).thenReturn(Optional.of(board("Office Pool")));
        when(matches.findByLeaderboardName("Office Pool")).thenReturn(List.of(match("Priya", 3, "Sam", 1)));

        mvc.perform(get("/share/{board}", "Office Pool").param("from", "http://localhost:3000"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/html;charset=UTF-8"))
                .andExpect(content().string(containsString(
                        "<meta property=\"og:title\" content=\"Office Pool · Leaderboard\">")))
                .andExpect(content().string(containsString("Priya leads with 1016 Elo · 1 match · 2 players")))
                .andExpect(content().string(containsString(
                        "http-equiv=\"refresh\" content=\"0; url=http://localhost:3000/leaderboard/Office%20Pool\"")))
                .andExpect(content().string(containsString(
                        "http://localhost:3000/share/Office%20Pool/image.png?v=")));
    }

    @Test
    void linksOnTheFrontendsAddressStayThere() throws Exception {
        when(leaderboards.findById("Pool")).thenReturn(Optional.of(board("Pool")));
        when(matches.findByLeaderboardName("Pool")).thenReturn(List.of(match("Priya", 3, "Sam", 1)));

        mvc.perform(get("/share/{board}", "Pool").header("X-Share-Origin", "http://localhost:3000"))
                .andExpect(content().string(containsString("url=http://localhost:3000/leaderboard/Pool\"")));
        mvc.perform(get("/share/{board}", "Pool").header("X-Share-Origin", "https://evil.example"))
                .andExpect(content().string(containsString("url=https://scores.example/leaderboard/Pool\"")));
    }

    @Test
    void previewPictureIsServedForTheBoard() throws Exception {
        when(leaderboards.findById("Pool")).thenReturn(Optional.of(board("Pool")));
        when(matches.findByLeaderboardName("Pool")).thenReturn(List.of(match("Priya", 3, "Sam", 1)));

        mvc.perform(get("/share/{board}/image.png", "Pool"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"));
        mvc.perform(get("/share/{board}/image.png", "Nope"))
                .andExpect(status().isNotFound());
    }

    @Test
    void previewPictureShowsTheBoardsOwnPlayersAndRanking() {
        Leaderboard board = board("Backgammon");
        board.setRankBy(RankBy.MATCH_WINS);
        Match first = match("Theo", 3, "Marcos", 1);
        Match second = match("Theo", 2, "Marcos", 2);
        second.setTimestamp(2);

        SharePreview.Card card = SharePreview.card(board, List.of(second, first));
        assertEquals(List.of(
                new SharePreview.Row("Theo", 1, "WIN", "WD"),
                new SharePreview.Row("Marcos", 0, "WINS", "LD")), card.rows());
        assertNotEquals(card.version(), SharePreview.card(board, List.of(first)).version());
    }

    @Test
    void boardNamesAreEscaped() throws Exception {
        String evil = "<script>alert(1)<\\script>\"";
        when(leaderboards.findById(evil)).thenReturn(Optional.of(board(evil)));
        when(matches.findByLeaderboardName(evil)).thenReturn(List.of());

        mvc.perform(get("/share/{board}", evil))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("<script>alert"))))
                .andExpect(content().string(containsString("&lt;script&gt;alert(1)&lt;\\script&gt;&quot;")))
                .andExpect(content().string(containsString("No games yet")));
    }

    @Test
    void unknownBoardGoesToTheHomePage() throws Exception {
        when(leaderboards.findById("Nope")).thenReturn(Optional.empty());

        mvc.perform(get("/share/{board}", "Nope"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("url=https://scores.example/\"")));
    }
}
