package com.leaderboard.backend;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The picture chat apps show for a shared board: its name and its real top
 * three, in the app's dark theme. Colours mirror frontend/src/index.css.
 */
public final class SharePreview {

    static final int WIDTH = 1200;
    static final int HEIGHT = 630;
    private static final int MAX_ROWS = 3;
    private static final int FORM_LENGTH = 5;

    /** One player in the picture. {@code form} is their latest results, oldest first, e.g. "WLWWD". */
    public record Row(String player, long score, String unit, String form) {
    }

    /** Everything the picture shows, so two equal cards always look the same. */
    public record Card(String board, int season, int matchCount, int playerCount, List<Row> rows) {
        /** Changes whenever the picture would, so chat apps don't reuse an old one. */
        public String version() {
            return Integer.toHexString(hashCode());
        }
    }

    private static final Color BACKGROUND = new Color(0x0d0d0d);
    private static final Color CARD = new Color(0x141414);
    private static final Color BORDER = new Color(0x2a2a2a);
    private static final Color TEXT = new Color(0xf0ede6);
    private static final Color MUTED = new Color(0x888888);
    private static final Color ACCENT = new Color(0xe8c96d);
    private static final Color[] RANKS = {ACCENT, new Color(0xb0b0b0), new Color(0xcd7f32)};
    private static final Color WIN = new Color(0x55a570);
    private static final Color DRAW = new Color(0x57554f);
    private static final Color LOSS = new Color(0xb8453d);

    private SharePreview() {
    }

    /** The current season's card, ordered by the board's own ranking. */
    public static Card card(Leaderboard board, List<Match> allMatches) {
        int season = board.getCurrentSeason();
        List<Match> matches = allMatches.stream()
                .filter(m -> m.getSeason() == season)
                .sorted(Comparator.comparingLong(Match::getTimestamp)
                        .thenComparing(m -> m.getId() == null ? 0L : m.getId()))
                .toList();
        List<Elo.Standing> standings = Elo.standings(matches, board.getRankBy());
        List<Row> rows = standings.stream().limit(MAX_ROWS)
                .map(s -> row(s, board.getRankBy(), form(matches, s.player())))
                .toList();
        return new Card(board.getName(), season, matches.size(), standings.size(), rows);
    }

    private static Row row(Elo.Standing s, RankBy rankBy, String form) {
        return switch (rankBy) {
            case ELO -> new Row(s.player(), s.roundedRating(), "ELO", form);
            case MATCH_WINS -> new Row(s.player(), s.matchWins(), s.matchWins() == 1 ? "WIN" : "WINS", form);
            case GAME_WINS -> new Row(s.player(), s.gameWins(), s.gameWins() == 1 ? "GAME" : "GAMES", form);
        };
    }

    /** Mirrors playerResult in frontend/src/stats.js: a shared top score is a draw. */
    private static String form(List<Match> ordered, String player) {
        String key = PlayerNames.key(player);
        StringBuilder results = new StringBuilder();
        for (Match match : ordered) {
            int top = match.getParticipants().stream().mapToInt(MatchParticipant::getGamesWon).max().orElse(0);
            long sharing = match.getParticipants().stream().filter(p -> p.getGamesWon() == top).count();
            match.getParticipants().stream()
                    .filter(p -> PlayerNames.key(p.getPlayerName()).equals(key))
                    .findFirst()
                    .ifPresent(p -> results.append(p.getGamesWon() < top ? 'L' : sharing == 1 ? 'W' : 'D'));
        }
        return results.substring(Math.max(0, results.length() - FORM_LENGTH));
    }

    /** Draws the card as a PNG. */
    public static byte[] png(Card card) throws IOException {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setColor(BACKGROUND);
            g.fillRect(0, 0, WIDTH, HEIGHT);
            g.setPaint(new RadialGradientPaint(1020, 0, 640, new float[]{0, 1},
                    new Color[]{new Color(232, 201, 109, 24), new Color(232, 201, 109, 0)}));
            g.fillRect(0, 0, WIDTH, HEIGHT);

            // Without any games there's nothing to put on the right.
            drawTitle(g, card, card.rows().isEmpty() ? WIDTH - 160 : 510);
            drawRows(g, card);
        } finally {
            g.dispose();
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static void drawTitle(Graphics2D g, Card card, int maxWidth) {
        String name = card.board().toUpperCase(Locale.ROOT);
        float size = 150;
        List<String> lines = wrap(g, name, Fonts.TITLE.deriveFont(size), maxWidth);
        while (size > 60 && (lines.size() > 3 || lines.size() * size * 0.92 > 340
                || widest(g, lines, Fonts.TITLE.deriveFont(size)) > maxWidth)) {
            size -= 5;
            lines = wrap(g, name, Fonts.TITLE.deriveFont(size), maxWidth);
        }
        Font title = Fonts.TITLE.deriveFont(size);
        if (lines.size() > 3) {
            lines = List.of(lines.get(0), lines.get(1), lines.get(2) + "…");
        }

        float lineHeight = size * 0.92f;
        float capHeight = size * 0.7f;
        float top = (HEIGHT - (22 + 30 + capHeight + lineHeight * (lines.size() - 1) + 58)) / 2;

        g.setColor(MUTED);
        String eyebrow = card.season() > 1 ? "LEADERBOARD · SEASON " + card.season() : "LEADERBOARD";
        drawSpaced(g, eyebrow, Fonts.BODY.deriveFont(22f), 80, top + 18, 5);

        g.setColor(ACCENT);
        float baseline = top + 52 + capHeight;
        for (String line : lines) {
            draw(g, fit(g, line, title, maxWidth), title, 80, baseline);
            baseline += lineHeight;
        }

        g.setColor(TEXT);
        String summary = card.matchCount() == 0 ? "No games yet. Join in and get on the board!"
                : count(card.matchCount(), "match", "matches") + " · " + count(card.playerCount(), "player", "players");
        draw(g, summary, Fonts.BODY.deriveFont(30f), 80, baseline - lineHeight + 58);
    }

    private static String count(int n, String one, String many) {
        return n + " " + (n == 1 ? one : many);
    }

    private static void drawRows(Graphics2D g, Card card) {
        int x = 650;
        int width = 470;
        int height = 107;
        int gap = 14;
        int n = card.rows().size();
        int y = (HEIGHT - (n * height + (n - 1) * gap)) / 2;
        for (int i = 0; i < n; i++, y += height + gap) {
            Row row = card.rows().get(i);
            RoundRectangle2D box = new RoundRectangle2D.Float(x, y, width, height, 32, 32);
            g.setColor(CARD);
            g.fill(box);
            g.setColor(BORDER);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(box);

            Color rank = RANKS[i];
            g.setColor(new Color(rank.getRed(), rank.getGreen(), rank.getBlue(), 42));
            g.fill(new Ellipse2D.Float(x + 25, y + height / 2f - 22, 44, 44));
            g.setColor(rank);
            drawCentred(g, String.valueOf(i + 1), Fonts.BOLD.deriveFont(20f), x + 47, y + height / 2f + 7);

            Font unitFont = Fonts.BODY.deriveFont(15f);
            float unitX = x + width - 26 - spacedWidth(g, row.unit(), unitFont, 2);
            g.setColor(MUTED);
            drawSpaced(g, row.unit(), unitFont, unitX, y + 67, 2);
            Font scoreFont = Fonts.TITLE.deriveFont(48f);
            String score = String.valueOf(row.score());
            float scoreX = unitX - 9 - width(g, score, scoreFont);
            g.setColor(TEXT);
            draw(g, score, scoreFont, scoreX, y + 67);

            Font nameFont = Fonts.BODY.deriveFont(29f);
            draw(g, fit(g, row.player(), nameFont, scoreX - 20 - (x + 87)), nameFont, x + 87, y + 49);
            for (int j = 0; j < row.form().length(); j++) {
                char result = row.form().charAt(j);
                int chipX = x + 87 + j * 25;
                g.setColor(result == 'W' ? WIN : result == 'L' ? LOSS : DRAW);
                g.fill(new RoundRectangle2D.Float(chipX, y + 66, 20, 20, 8, 8));
                g.setColor(result == 'D' ? TEXT : CARD);
                drawCentred(g, String.valueOf(result), Fonts.BOLD.deriveFont(12f), chipX + 10, y + 80.5f);
            }
        }
    }

    // ── Text ──────────────────────────────────────────

    /** Loaded on first use, so a server without font support still starts. */
    private static final class Fonts {
        static final Font TITLE = load("BebasNeue-Regular");
        static final Font BODY = load("DMSans-Regular");
        static final Font BOLD = load("DMSans-SemiBold");

        private static Font load(String name) {
            try (InputStream in = SharePreview.class.getResourceAsStream("/fonts/" + name + ".ttf")) {
                return Font.createFont(Font.TRUETYPE_FONT, in);
            } catch (IOException | FontFormatException e) {
                throw new IllegalStateException("Couldn't load font " + name, e);
            }
        }
    }

    private record Run(String text, Font font) {
    }

    /**
     * Splits text into stretches one font can draw. Names can be in any
     * alphabet: what the app's fonts lack (e.g. Greek) uses a system font,
     * and anything neither can draw (e.g. emoji) is left out.
     */
    private static List<Run> runs(String text, Font font) {
        Font fallback = null;
        List<Run> runs = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        Font currentFont = font;
        for (int cp : text.codePoints().toArray()) {
            Font use = font;
            if (!font.canDisplay(cp)) {
                if (fallback == null) {
                    fallback = new Font(Font.SANS_SERIF, font.getFontName().contains("Bebas") ? Font.BOLD : Font.PLAIN, 1)
                            .deriveFont(font.getSize2D() * (font.getFontName().contains("Bebas") ? 0.8f : 0.95f));
                }
                if (!fallback.canDisplay(cp)) {
                    continue;
                }
                use = fallback;
            }
            if (use != currentFont && !current.isEmpty()) {
                runs.add(new Run(current.toString(), currentFont));
                current.setLength(0);
            }
            currentFont = use;
            current.appendCodePoint(cp);
        }
        if (!current.isEmpty()) {
            runs.add(new Run(current.toString(), currentFont));
        }
        return runs;
    }

    private static float width(Graphics2D g, String text, Font font) {
        float width = 0;
        for (Run run : runs(text, font)) {
            width += (float) run.font().getStringBounds(run.text(), g.getFontRenderContext()).getWidth();
        }
        return width;
    }

    private static void draw(Graphics2D g, String text, Font font, float x, float y) {
        for (Run run : runs(text, font)) {
            g.setFont(run.font());
            g.drawString(run.text(), x, y);
            x += (float) run.font().getStringBounds(run.text(), g.getFontRenderContext()).getWidth();
        }
    }

    private static void drawCentred(Graphics2D g, String text, Font font, float x, float y) {
        draw(g, text, font, x - width(g, text, font) / 2, y);
    }

    private static float spacedWidth(Graphics2D g, String text, Font font, float spacing) {
        return width(g, text, font) + spacing * (text.length() - 1);
    }

    private static void drawSpaced(Graphics2D g, String text, Font font, float x, float y, float spacing) {
        for (String letter : text.split("")) {
            draw(g, letter, font, x, y);
            x += width(g, letter, font) + spacing;
        }
    }

    /** Shortens text with an ellipsis until it fits. */
    private static String fit(Graphics2D g, String text, Font font, float maxWidth) {
        if (width(g, text, font) <= maxWidth) {
            return text;
        }
        int[] letters = text.codePoints().toArray();
        for (int n = letters.length - 1; n > 0; n--) {
            String shorter = new String(letters, 0, n).stripTrailing() + "…";
            if (width(g, shorter, font) <= maxWidth) {
                return shorter;
            }
        }
        return "…";
    }

    private static List<String> wrap(Graphics2D g, String text, Font font, float maxWidth) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : text.trim().split("\\s+")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && width(g, longer, font) > maxWidth) {
                lines.add(line);
                line = word;
            } else {
                line = longer;
            }
        }
        lines.add(line);
        return lines;
    }

    private static float widest(Graphics2D g, List<String> lines, Font font) {
        return (float) lines.stream().mapToDouble(l -> width(g, l, font)).max().orElse(0);
    }
}
