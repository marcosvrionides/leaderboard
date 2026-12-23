package com.leaderboard.backend;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Everything the owner's usage dashboard shows for a period. */
public record UsageStats(
        int devices,
        int newDevices,
        int visits,
        long averageVisitSeconds,
        long totalSeconds,
        long actionCount,
        String barSize,
        List<Bar> timeline,
        List<Count> countries,
        List<Count> sources,
        List<Count> deviceTypes,
        List<Count> browsers,
        List<Count> pages,
        List<Count> actions,
        List<Visit> recentVisits) {

    static final int MAX_RECENT_VISITS = 100;
    static final int MAX_PAGES = 20;

    /** start: when this hour, day or month began. */
    public record Bar(long start, int devices, int visits) {
    }

    /** How often something happened, and on how many different devices. label is null when unknown. */
    public record Count(String label, long count, long devices) {
    }

    public record Event(long at, String name, String path) {
    }

    /** visitor is a short label for telling devices apart, not the device's full id. */
    public record Visit(String id, String visitor, boolean newDevice, long startedAt, long activeSeconds,
                        String country, String timeZone, String source, String device, String browser, String os,
                        List<Event> events) {
    }

    /**
     * @param visits        visits in the period, newest first
     * @param knownVisitors devices that had visited before the period
     * @param recentEvents  events of the first MAX_RECENT_VISITS visits, oldest first
     * @param barSize       HOURS, DAYS or MONTHS
     */
    static UsageStats of(List<SiteVisit> visits, Set<String> knownVisitors, List<Count> pages, List<Count> actions,
                         List<SiteEvent> recentEvents, ZonedDateTime from, ZonedDateTime to, ChronoUnit barSize) {
        Map<String, List<SiteEvent>> eventsByVisit = recentEvents.stream()
                .collect(Collectors.groupingBy(SiteEvent::getVisitId));

        // The visit each new device first arrived on (visits are newest first, so the last one wins).
        Map<String, String> firstVisit = new HashMap<>();
        visits.stream().filter(v -> !knownVisitors.contains(v.getVisitorId()))
                .forEach(v -> firstVisit.put(v.getVisitorId(), v.getId()));

        long total = visits.stream().mapToLong(SiteVisit::getActiveSeconds).sum();
        return new UsageStats(
                (int) visits.stream().map(SiteVisit::getVisitorId).distinct().count(),
                firstVisit.size(),
                visits.size(),
                visits.isEmpty() ? 0 : Math.round((double) total / visits.size()),
                total,
                actions.stream().mapToLong(Count::count).sum(),
                barName(barSize),
                timeline(visits, from, to, barSize),
                count(visits, SiteVisit::getCountry),
                count(visits, SiteVisit::getSource),
                count(visits, SiteVisit::getDevice),
                count(visits, SiteVisit::getBrowser),
                pages,
                actions,
                visits.stream().limit(MAX_RECENT_VISITS)
                        .map(v -> visit(v, v.getId().equals(firstVisit.get(v.getVisitorId())),
                                eventsByVisit.getOrDefault(v.getId(), List.of())))
                        .toList());
    }

    private static Visit visit(SiteVisit v, boolean newDevice, List<SiteEvent> events) {
        return new Visit(v.getId(), v.getVisitorId().substring(0, 6), newDevice, v.getStartedAt(),
                v.getActiveSeconds(), v.getCountry(), v.getTimeZone(), v.getSource(), v.getDevice(), v.getBrowser(),
                v.getOs(), events.stream().map(e -> new Event(e.getAt(), e.getName(), e.getPath())).toList());
    }

    /** One bar per hour, day or month in the period, including those when nobody came. */
    private static List<Bar> timeline(List<SiteVisit> visits, ZonedDateTime from, ZonedDateTime to, ChronoUnit size) {
        Map<Long, List<SiteVisit>> byBar = visits.stream().collect(Collectors.groupingBy(v -> barStart(
                Instant.ofEpochMilli(v.getStartedAt()).atZone(from.getZone()), size).toInstant().toEpochMilli()));
        List<Bar> bars = new ArrayList<>();
        for (ZonedDateTime t = barStart(from, size); !t.isAfter(to); t = barStart(t.plus(1, size), size)) {
            long start = t.toInstant().toEpochMilli();
            List<SiteVisit> during = byBar.getOrDefault(start, List.of());
            bars.add(new Bar(start, (int) during.stream().map(SiteVisit::getVisitorId).distinct().count(),
                    during.size()));
        }
        return bars;
    }

    /** What the dashboard calls each size of bar. */
    private static String barName(ChronoUnit size) {
        return switch (size) {
            case HOURS -> "hour";
            case DAYS -> "day";
            default -> "month";
        };
    }

    private static ZonedDateTime barStart(ZonedDateTime time, ChronoUnit size) {
        return switch (size) {
            case HOURS -> time.truncatedTo(ChronoUnit.HOURS);
            case DAYS -> time.toLocalDate().atStartOfDay(time.getZone());
            default -> time.toLocalDate().withDayOfMonth(1).atStartOfDay(time.getZone());
        };
    }

    /** Counts visits by label, most devices first. */
    private static List<Count> count(List<SiteVisit> visits, Function<SiteVisit, String> label) {
        Map<String, List<SiteVisit>> groups = new LinkedHashMap<>();
        visits.forEach(v -> groups.computeIfAbsent(label.apply(v), k -> new ArrayList<>()).add(v));
        return groups.entrySet().stream()
                .map(e -> new Count(e.getKey(), e.getValue().size(),
                        e.getValue().stream().map(SiteVisit::getVisitorId).distinct().count()))
                .sorted(Comparator.comparingLong(Count::devices).thenComparingLong(Count::count).reversed())
                .toList();
    }
}
