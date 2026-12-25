package com.leaderboard.backend;

import org.springframework.http.HttpStatus;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.Optional;

/**
 * The periods the usage dashboard can show, all ending now. "This" week,
 * month or year starts on its first day; "past" ones reach back that long
 * from today, whole days included.
 */
enum StatsPeriod {
    TODAY, PAST_24_HOURS, THIS_WEEK, PAST_WEEK, THIS_MONTH, PAST_MONTH, THIS_YEAR, PAST_YEAR, MAX;

    /** Longer periods than this are charted by month rather than by day. */
    private static final int MAX_DAILY_BARS = 92;

    /** Like {@link #parse}, but an unknown name is an error to show the user. */
    static StatsPeriod require(String value) {
        return parse(value).orElseThrow(
                () -> new ApiException(HttpStatus.BAD_REQUEST, "That's not a period the dashboard knows."));
    }

    /** The named time zone, or UTC if there's no such zone. */
    static ZoneId zone(String name) {
        try {
            return ZoneId.of(name);
        } catch (DateTimeException e) {
            return ZoneOffset.UTC;
        }
    }

    /** Parses names as used in the address, e.g. "past-24-hours". */
    static Optional<StatsPeriod> parse(String value) {
        return Arrays.stream(values())
                .filter(p -> p.name().toLowerCase().replace('_', '-').equals(value))
                .findFirst();
    }

    /** When the period starts, or null if it goes back to the very first visit. */
    ZonedDateTime start(ZonedDateTime now) {
        ZonedDateTime today = now.toLocalDate().atStartOfDay(now.getZone());
        return switch (this) {
            case TODAY -> today;
            case PAST_24_HOURS -> now.minusHours(24);
            case THIS_WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case PAST_WEEK -> today.minusDays(6);
            case THIS_MONTH -> today.withDayOfMonth(1);
            case PAST_MONTH -> today.minusMonths(1).plusDays(1);
            case THIS_YEAR -> today.withDayOfYear(1);
            case PAST_YEAR -> today.minusYears(1).plusDays(1);
            case MAX -> null;
        };
    }

    /** How much time each bar of the chart covers: HOURS, DAYS or MONTHS. */
    ChronoUnit barSize(ZonedDateTime from, ZonedDateTime now) {
        return switch (this) {
            case TODAY, PAST_24_HOURS -> ChronoUnit.HOURS;
            case THIS_WEEK, PAST_WEEK, THIS_MONTH, PAST_MONTH -> ChronoUnit.DAYS;
            case THIS_YEAR, PAST_YEAR, MAX ->
                    ChronoUnit.DAYS.between(from, now) < MAX_DAILY_BARS ? ChronoUnit.DAYS : ChronoUnit.MONTHS;
        };
    }
}
