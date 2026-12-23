package com.leaderboard.backend;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Collectors;

/** Which country a time zone is in, so visits can be placed without looking up IP addresses. */
final class TimeZoneCountries {

    private static final Map<String, String> COUNTRIES = load();

    private TimeZoneCountries() {
    }

    /** The ISO country code, or null if the zone isn't tied to a country (e.g. UTC). */
    static String countryOf(String timeZone) {
        return timeZone == null ? null : COUNTRIES.get(timeZone);
    }

    private static Map<String, String> load() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                TimeZoneCountries.class.getResourceAsStream("/timezone-countries.txt"), StandardCharsets.UTF_8))) {
            return reader.lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .map(line -> line.split(" "))
                    .collect(Collectors.toMap(p -> p[0], p -> p[1]));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
