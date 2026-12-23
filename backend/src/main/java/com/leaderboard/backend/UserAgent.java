package com.leaderboard.backend;

import java.util.regex.Pattern;

/** A rough reading of a browser's User-Agent header: good enough for usage statistics. */
record UserAgent(String device, String browser, String os) {

    private static final Pattern BOT = Pattern.compile(
            "bot\\b|crawl|spider|slurp|headless|lighthouse|facebookexternalhit|preview", Pattern.CASE_INSENSITIVE);

    static boolean isBot(String ua) {
        return ua == null || ua.isBlank() || BOT.matcher(ua).find();
    }

    /** @param touch whether the screen takes touch; iPads otherwise claim to be Macs */
    static UserAgent parse(String ua, boolean touch) {
        boolean ipad = ua.contains("iPad") || (ua.contains("Macintosh") && touch);
        String os = ipad || ua.contains("iPhone") || ua.contains("iPod") ? "iOS"
                : ua.contains("Android") ? "Android"
                : ua.contains("Windows") ? "Windows"
                : ua.contains("Macintosh") ? "macOS"
                : ua.contains("CrOS") ? "ChromeOS"
                : ua.contains("Linux") ? "Linux"
                : "Other";
        String device = ipad || (os.equals("Android") && !ua.contains("Mobile")) ? "Tablet"
                : os.equals("iOS") || os.equals("Android") || ua.contains("Mobile") ? "Phone"
                : "Computer";
        // Order matters: most browsers also claim to be Chrome and Safari.
        String browser = ua.contains("Edg") ? "Edge"
                : ua.contains("OPR/") || ua.contains("OPT/") ? "Opera"
                : ua.contains("SamsungBrowser") ? "Samsung Internet"
                : ua.contains("Firefox/") || ua.contains("FxiOS") ? "Firefox"
                : ua.contains("Chrome/") || ua.contains("CriOS") ? "Chrome"
                : ua.contains("Safari/") ? "Safari"
                : ua.contains("AppleWebKit") ? "In-app browser"
                : "Other";
        return new UserAgent(device, browser, os);
    }
}
