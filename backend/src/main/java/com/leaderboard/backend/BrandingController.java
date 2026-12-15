package com.leaderboard.backend;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

/** Pro branding: an accent colour and a logo, shown on the board, profiles and TV mode. */
@RestController
@RequestMapping("/api/leaderboards/{name}")
public class BrandingController {

    /** Accent colours on offer; the frontend defines each one for light and dark themes. */
    public static final List<String> ACCENTS = List.of("gold", "coral", "teal", "violet", "green", "blue");

    private final BoardAccess boardAccess;
    private final ProGate pro;
    private final LeaderboardRepository boards;
    private final BoardLogoRepository logos;

    public BrandingController(BoardAccess boardAccess, ProGate pro, LeaderboardRepository boards,
                              BoardLogoRepository logos) {
        this.boardAccess = boardAccess;
        this.pro = pro;
        this.boards = boards;
        this.logos = logos;
    }

    public record BrandingRequest(String accent) {
    }

    @PutMapping("/branding")
    public BoardDetails setAccent(
            @PathVariable String name,
            @RequestHeader("X-Leaderboard-Password") String password,
            @RequestBody BrandingRequest request) {
        Leaderboard board = boardAccess.requireWithPassword(name, password);
        pro.requirePro(board);
        String accent = request.accent();
        if (accent != null && !ACCENTS.contains(accent)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "That colour isn't available.");
        }
        board.setAccent("gold".equals(accent) ? null : accent);
        return BoardDetails.of(boards.save(board), pro);
    }

    @PutMapping(value = "/logo", consumes = {MediaType.IMAGE_JPEG_VALUE, MediaType.IMAGE_PNG_VALUE})
    @Transactional
    public BoardDetails setLogo(
            @PathVariable String name,
            @RequestHeader("X-Leaderboard-Password") String password,
            HttpServletRequest request) throws IOException {
        Leaderboard board = boardAccess.requireWithPassword(name, password);
        pro.requirePro(board);
        PhotoProcessor.Processed logo = PhotoProcessor.processLogo(PhotoProcessor.readLimited(request.getInputStream()));
        BoardLogo row = logos.findById(name).orElseGet(BoardLogo::new);
        row.setBoardName(name);
        row.setData(logo.jpeg());
        logos.save(row);
        board.setLogoUpdatedAt(System.currentTimeMillis());
        return BoardDetails.of(boards.save(board), pro);
    }

    /** Removing a logo is allowed even after Pro ends. */
    @DeleteMapping("/logo")
    @Transactional
    public BoardDetails removeLogo(
            @PathVariable String name,
            @RequestHeader("X-Leaderboard-Password") String password) {
        Leaderboard board = boardAccess.requireWithPassword(name, password);
        logos.deleteById(name);
        board.setLogoUpdatedAt(null);
        return BoardDetails.of(boards.save(board), pro);
    }

    /** The logo image. URLs carry ?v=<logoVersion>, so it can be cached for a long time. */
    @GetMapping("/logo")
    public ResponseEntity<byte[]> logo(@PathVariable String name) {
        Leaderboard board = boardAccess.require(name);
        if (!pro.isPro(board)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "No logo.");
        }
        BoardLogo row = logos.findById(name)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No logo."));
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(row.getData());
    }
}
