package com.leaderboard.backend;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Photos, comments and reactions on matches. Adding or deleting photos and
 * comments needs the board password; anyone viewing can react.
 */
@RestController
@RequestMapping("/api")
public class SocialController {

    private final SocialService social;
    private final BoardAccess boardAccess;

    public SocialController(SocialService social, BoardAccess boardAccess) {
        this.social = social;
        this.boardAccess = boardAccess;
    }

    @GetMapping("/leaderboards/{board}/social")
    public Map<Long, SocialService.MatchSocial> feed(
            @PathVariable String board,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId) {
        boardAccess.require(board);
        return social.feed(board, deviceId);
    }

    // ── Photos ───────────────────────────────────────────────────────────

    /** Upload one photo (raw JPEG or PNG body). */
    @PostMapping(value = "/matches/{id}/photos", consumes = {MediaType.IMAGE_JPEG_VALUE, MediaType.IMAGE_PNG_VALUE})
    public SocialService.PhotoView addPhoto(
            @PathVariable long id,
            @RequestHeader("X-Leaderboard-Password") String password,
            HttpServletRequest request) throws IOException {
        Match match = social.requireMatch(id);
        boardAccess.requireWithPassword(match.getLeaderboard().getName(), password);
        byte[] upload = PhotoProcessor.readLimited(request.getInputStream());
        return social.addPhoto(match, upload);
    }

    /** The photo itself. Photos never change, so browsers can cache them for good. */
    @GetMapping("/photos/{id}")
    public ResponseEntity<byte[]> photo(@PathVariable String id) {
        MatchPhoto photo = social.photo(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .body(photo.getData());
    }

    @DeleteMapping("/photos/{id}")
    public ResponseEntity<Void> deletePhoto(
            @PathVariable String id,
            @RequestHeader("X-Leaderboard-Password") String password) {
        boardAccess.requireWithPassword(social.photoBoard(id), password);
        social.deletePhoto(id);
        return ResponseEntity.noContent().build();
    }

    // ── Comments ─────────────────────────────────────────────────────────

    public record CommentRequest(String author, String body) {
    }

    @PostMapping("/matches/{id}/comments")
    public SocialService.CommentView addComment(
            @PathVariable long id,
            @RequestHeader("X-Leaderboard-Password") String password,
            @RequestBody CommentRequest request) {
        Match match = social.requireMatch(id);
        boardAccess.requireWithPassword(match.getLeaderboard().getName(), password);
        return social.addComment(match, request.author(), request.body());
    }

    @DeleteMapping("/comments/{id}")
    public ResponseEntity<Void> deleteComment(
            @PathVariable long id,
            @RequestHeader("X-Leaderboard-Password") String password) {
        boardAccess.requireWithPassword(social.commentBoard(id), password);
        social.deleteComment(id);
        return ResponseEntity.noContent().build();
    }

    // ── Reactions ────────────────────────────────────────────────────────

    public record ReactionRequest(String emoji) {
    }

    /** Toggles this device's reaction. No password: anyone viewing can react. */
    @PostMapping("/matches/{id}/reactions")
    public List<SocialService.ReactionView> react(
            @PathVariable long id,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId,
            @RequestBody ReactionRequest request) {
        return social.toggleReaction(social.requireMatch(id), request.emoji(), deviceId);
    }
}
