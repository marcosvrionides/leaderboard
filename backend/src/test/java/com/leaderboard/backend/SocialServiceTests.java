package com.leaderboard.backend;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SocialServiceTests {

    private PhotoRepository photos;
    private CommentRepository comments;
    private ReactionRepository reactions;
    private SocialService service;
    private Match match;

    @BeforeEach
    void setUp() {
        photos = mock(PhotoRepository.class);
        comments = mock(CommentRepository.class);
        reactions = mock(ReactionRepository.class);
        service = new SocialService(mock(MatchRepository.class), photos, comments, reactions,
                new ProGate(BillingTestSettings.off()));
        match = new Match();
        match.setId(7L);
        Leaderboard board = new Leaderboard();
        board.setName("Pool");
        match.setLeaderboard(board);
        // Like the database, saving assigns an id.
        when(comments.save(any())).thenAnswer(inv -> {
            MatchComment c = inv.getArgument(0);
            ReflectionTestUtils.setField(c, "id", 1L);
            return c;
        });
    }

    private static MatchReaction reaction(String emoji, String device) {
        MatchReaction r = new MatchReaction();
        r.setEmoji(emoji);
        r.setDeviceId(device);
        return r;
    }

    @Test
    void reactionsAreCountedInAFixedOrderWithMineMarked() {
        List<SocialService.ReactionView> summary = SocialService.summarise(List.of(
                reaction("😂", "device-aaaa"),
                reaction("🔥", "device-bbbb"),
                reaction("🔥", "device-aaaa"),
                reaction("🔥", "device-cccc")), "device-aaaa");

        assertEquals(List.of(
                new SocialService.ReactionView("🔥", 3, true),
                new SocialService.ReactionView("😂", 1, true)), summary);
        assertFalse(SocialService.summarise(List.of(reaction("🔥", "device-bbbb")), "device-aaaa").get(0).mine());
    }

    @Test
    void reactingTwiceRemovesTheReaction() {
        MatchReaction existing = reaction("🔥", "device-aaaa");
        when(reactions.findByMatchIdAndEmojiAndDeviceId(7L, "🔥", "device-aaaa")).thenReturn(Optional.of(existing));
        service.toggleReaction(match, "🔥", "device-aaaa");
        verify(reactions).delete(existing);
        verify(reactions, never()).save(any());

        when(reactions.findByMatchIdAndEmojiAndDeviceId(7L, "👏", "device-aaaa")).thenReturn(Optional.empty());
        service.toggleReaction(match, "👏", "device-aaaa");
        verify(reactions).save(any());
    }

    @Test
    void onlyTheOfferedReactionsAndRealDeviceIdsAreAccepted() {
        assertThrows(ApiException.class, () -> service.toggleReaction(match, "💩", "device-aaaa"));
        assertThrows(ApiException.class, () -> service.toggleReaction(match, "🔥", null));
        assertThrows(ApiException.class, () -> service.toggleReaction(match, "🔥", "<script>"));
    }

    @Test
    void commentsAreTidiedAndChecked() {
        SocialService.CommentView c = service.addComment(match, "  Marcos   V ", "  Good game!  ");
        assertEquals("Marcos V", c.author());
        assertEquals("Good game!", c.body());

        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class, () -> service.addComment(match, " ", "hi")).getStatus());
        assertThrows(ApiException.class, () -> service.addComment(match, "Sam", "   "));
        assertThrows(ApiException.class, () -> service.addComment(match, "Sam", "x".repeat(501)));
        assertThrows(ApiException.class, () -> service.addComment(match, "x".repeat(41), "hi"));
    }

    @Test
    void photosPerMatchAreCapped() {
        when(photos.countByMatchId(7L)).thenReturn((long) SocialService.MAX_PHOTOS_PER_MATCH);
        ApiException ex = assertThrows(ApiException.class, () -> service.addPhoto(match, new byte[]{1}));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void freeBoardsAreCappedOnlyOnceProExists() {
        when(photos.countByMatchLeaderboardName("Pool")).thenReturn(ProGate.FREE_PHOTO_LIMIT);
        SocialService withPro = new SocialService(mock(MatchRepository.class), photos, comments, reactions,
                new ProGate(BillingTestSettings.on()));
        ApiException ex = assertThrows(ApiException.class, () -> withPro.addPhoto(match, new byte[]{1}));
        assertEquals(HttpStatus.PAYMENT_REQUIRED, ex.getStatus());
        assertTrue(ex.getMessage().contains("Upgrade"), ex.getMessage());

        // While billing is off (today), there's no board-wide cap.
        ApiException notCapped = assertThrows(ApiException.class, () -> service.addPhoto(match, new byte[]{1}));
        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, notCapped.getStatus(), "gets as far as reading the photo");
    }
}
