package com.leaderboard.backend;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;

/** Photos, comments and reactions on matches. */
@Service
public class SocialService {

    public static final int MAX_PHOTOS_PER_MATCH = 6;
    public static final int MAX_AUTHOR = 40;
    public static final int MAX_COMMENT = 500;
    /** The reactions on offer, in display order. A fixed set keeps them friendly and bounded. */
    public static final List<String> REACTIONS = List.of("🔥", "👏", "😂", "😮", "😢", "🏆");
    private static final Pattern DEVICE_ID = Pattern.compile("[A-Za-z0-9-]{8,64}");

    private final MatchRepository matches;
    private final PhotoRepository photos;
    private final CommentRepository comments;
    private final ReactionRepository reactions;
    private final ProGate pro;

    public SocialService(MatchRepository matches, PhotoRepository photos, CommentRepository comments,
                         ReactionRepository reactions, ProGate pro) {
        this.matches = matches;
        this.photos = photos;
        this.comments = comments;
        this.reactions = reactions;
        this.pro = pro;
    }

    // ── What the feed returns ────────────────────────────────────────────

    public record PhotoView(String id, int width, int height) {
    }

    public record CommentView(long id, String author, String body, long createdAt) {
    }

    public record ReactionView(String emoji, int count, boolean mine) {
    }

    public record MatchSocial(List<PhotoView> photos, List<CommentView> comments, List<ReactionView> reactions) {
    }

    /** Everything social on a board, keyed by match id (only matches that have something). */
    @Transactional(readOnly = true)
    public Map<Long, MatchSocial> feed(String board, String deviceId) {
        Map<Long, List<PhotoView>> photosByMatch = new TreeMap<>();
        for (PhotoInfo p : photos.findInfoByBoard(board)) {
            photosByMatch.computeIfAbsent(p.matchId(), k -> new ArrayList<>())
                    .add(new PhotoView(p.id(), p.width(), p.height()));
        }
        Map<Long, List<CommentView>> commentsByMatch = new TreeMap<>();
        for (MatchComment c : comments.findByBoard(board)) {
            commentsByMatch.computeIfAbsent(c.getMatch().getId(), k -> new ArrayList<>()).add(view(c));
        }
        Map<Long, List<MatchReaction>> reactionsByMatch = new TreeMap<>();
        for (MatchReaction r : reactions.findByBoard(board)) {
            reactionsByMatch.computeIfAbsent(r.getMatch().getId(), k -> new ArrayList<>()).add(r);
        }

        Map<Long, MatchSocial> feed = new TreeMap<>();
        for (Long id : union(photosByMatch.keySet(), commentsByMatch.keySet(), reactionsByMatch.keySet())) {
            feed.put(id, new MatchSocial(
                    photosByMatch.getOrDefault(id, List.of()),
                    commentsByMatch.getOrDefault(id, List.of()),
                    summarise(reactionsByMatch.getOrDefault(id, List.of()), deviceId)));
        }
        return feed;
    }

    private static List<Long> union(java.util.Set<Long> a, java.util.Set<Long> b, java.util.Set<Long> c) {
        java.util.TreeSet<Long> all = new java.util.TreeSet<>(a);
        all.addAll(b);
        all.addAll(c);
        return new ArrayList<>(all);
    }

    /** Counts per emoji in the fixed order, and whether this device reacted. */
    static List<ReactionView> summarise(List<MatchReaction> list, String deviceId) {
        Map<String, int[]> counts = new LinkedHashMap<>();
        Map<String, Boolean> mine = new LinkedHashMap<>();
        for (MatchReaction r : list) {
            counts.computeIfAbsent(r.getEmoji(), k -> new int[1])[0]++;
            if (r.getDeviceId().equals(deviceId)) {
                mine.put(r.getEmoji(), true);
            }
        }
        List<ReactionView> out = new ArrayList<>();
        for (String emoji : REACTIONS) {
            if (counts.containsKey(emoji)) {
                out.add(new ReactionView(emoji, counts.get(emoji)[0], mine.getOrDefault(emoji, false)));
            }
        }
        return out;
    }

    private static CommentView view(MatchComment c) {
        return new CommentView(c.getId(), c.getAuthor(), c.getBody(), c.getCreatedAt());
    }

    // ── Photos ───────────────────────────────────────────────────────────

    @Transactional
    public PhotoView addPhoto(Match match, byte[] upload) {
        if (photos.countByMatchId(match.getId()) >= MAX_PHOTOS_PER_MATCH) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "A match can have up to " + MAX_PHOTOS_PER_MATCH + " photos.");
        }
        Long boardLimit = pro.photoLimit(match.getLeaderboard());
        if (boardLimit != null && photos.countByMatchLeaderboardName(match.getLeaderboard().getName()) >= boardLimit) {
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, pro.isPro(match.getLeaderboard())
                    ? "This board has reached its " + boardLimit + " photos. Delete some to add more."
                    : "This board has reached its " + boardLimit
                            + " free photos. Upgrade to Leaderboards Pro for up to " + ProGate.PRO_PHOTO_LIMIT + ".");
        }
        PhotoProcessor.Processed processed = PhotoProcessor.process(upload);
        MatchPhoto photo = new MatchPhoto();
        photo.setId(UUID.randomUUID().toString());
        photo.setMatch(match);
        photo.setContentType("image/jpeg");
        photo.setWidth(processed.width());
        photo.setHeight(processed.height());
        photo.setCreatedAt(System.currentTimeMillis());
        photo.setData(processed.jpeg());
        photos.save(photo);
        return new PhotoView(photo.getId(), photo.getWidth(), photo.getHeight());
    }

    @Transactional(readOnly = true)
    public MatchPhoto photo(String id) {
        return photos.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "That photo doesn't exist."));
    }

    public String photoBoard(String id) {
        return photos.findBoardName(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "That photo doesn't exist."));
    }

    @Transactional
    public void deletePhoto(String id) {
        photos.deleteById(id);
    }

    // ── Comments ─────────────────────────────────────────────────────────

    @Transactional
    public CommentView addComment(Match match, String author, String body) {
        String a = author == null ? "" : author.trim().replaceAll("\\s+", " ");
        String b = body == null ? "" : body.strip();
        if (a.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Add your name so people know who's commenting.");
        }
        if (a.length() > MAX_AUTHOR) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Names must be " + MAX_AUTHOR + " characters or fewer.");
        }
        if (b.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Write something first.");
        }
        if (b.length() > MAX_COMMENT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Comments must be " + MAX_COMMENT + " characters or fewer.");
        }
        MatchComment c = new MatchComment();
        c.setMatch(match);
        c.setAuthor(a);
        c.setBody(b);
        c.setCreatedAt(System.currentTimeMillis());
        return view(comments.save(c));
    }

    public String commentBoard(long id) {
        return comments.findBoardName(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "That comment doesn't exist."));
    }

    @Transactional
    public void deleteComment(long id) {
        comments.deleteById(id);
    }

    // ── Reactions ────────────────────────────────────────────────────────

    /** Adds this device's reaction, or removes it if it was already there. */
    @Transactional
    public List<ReactionView> toggleReaction(Match match, String emoji, String deviceId) {
        if (!REACTIONS.contains(emoji)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "That reaction isn't available.");
        }
        if (deviceId == null || !DEVICE_ID.matcher(deviceId).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Missing device id.");
        }
        reactions.findByMatchIdAndEmojiAndDeviceId(match.getId(), emoji, deviceId).ifPresentOrElse(
                reactions::delete,
                () -> {
                    MatchReaction r = new MatchReaction();
                    r.setMatch(match);
                    r.setEmoji(emoji);
                    r.setDeviceId(deviceId);
                    r.setCreatedAt(System.currentTimeMillis());
                    reactions.save(r);
                });
        reactions.flush();
        return summarise(reactions.findByMatch(match.getId()), deviceId);
    }

    // ── Clean-up ─────────────────────────────────────────────────────────

    /** Removes a match's photos, comments and reactions (before the match itself is deleted). */
    @Transactional
    public void deleteForMatch(Long matchId) {
        photos.deleteByMatchId(matchId);
        comments.deleteByMatchId(matchId);
        reactions.deleteByMatchId(matchId);
    }

    public Match requireMatch(long id) {
        return matches.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "That match doesn't exist."));
    }
}
