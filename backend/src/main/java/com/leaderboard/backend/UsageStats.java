package com.leaderboard.backend;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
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
        int actionCount,
        List<Day> daily,
        List<Count> countries,
        List<Count> sources,
        List<Count> deviceTypes,
        List<Count> browsers,
        List<Count> pages,
        List<Count> actions,
        List<Visit> recentVisits) {

    static final int MAX_RECENT_VISITS = 100;
    static final int MAX_PAGES = 20;

    public record Day(LocalDate date, int devices, int visits) {
    }

    /** How often something happened, and on how many different devices. label is null when unknown. */
    public record Count(String label, int count, int devices) {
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
     * @param events        those visits' events, oldest first
     * @param knownVisitors devices that had visited before the period
     */
    static UsageStats of(List<SiteVisit> visits, List<SiteEvent> events, Set<String> knownVisitors,
                         LocalDate from, LocalDate to, ZoneId zone) {
        Map<String, String> visitorByVisit = visits.stream()
                .collect(Collectors.toMap(SiteVisit::getId, SiteVisit::getVisitorId));
        Map<String, List<SiteEvent>> eventsByVisit = events.stream()
                .collect(Collectors.groupingBy(SiteEvent::getVisitId));

        // The visit each new device first arrived on (visits are newest first, so the last one wins).
        Map<String, String> firstVisit = new HashMap<>();
        visits.stream().filter(v -> !knownVisitors.contains(v.getVisitorId()))
                .forEach(v -> firstVisit.put(v.getVisitorId(), v.getId()));

        long total = visits.stream().mapToLong(SiteVisit::getActiveSeconds).sum();
        List<SiteEvent> pageViews = events.stream().filter(e -> e.getName().equals(SiteEvent.PAGE_VIEW)).toList();
        List<SiteEvent> actions = events.stream().filter(e -> !e.getName().equals(SiteEvent.PAGE_VIEW)).toList();
        Function<SiteEvent, String> eventVisitor = e -> visitorByVisit.get(e.getVisitId());

        return new UsageStats(
                (int) visits.stream().map(SiteVisit::getVisitorId).distinct().count(),
                firstVisit.size(),
                visits.size(),
                visits.isEmpty() ? 0 : Math.round((double) total / visits.size()),
                total,
                actions.size(),
                daily(visits, from, to, zone),
                count(visits, SiteVisit::getCountry, SiteVisit::getVisitorId),
                count(visits, SiteVisit::getSource, SiteVisit::getVisitorId),
                count(visits, SiteVisit::getDevice, SiteVisit::getVisitorId),
                count(visits, SiteVisit::getBrowser, SiteVisit::getVisitorId),
                count(pageViews, SiteEvent::getPath, eventVisitor).stream().limit(MAX_PAGES).toList(),
                count(actions, SiteEvent::getName, eventVisitor),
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

    /** One entry per day in the period, including days nobody came. */
    private static List<Day> daily(List<SiteVisit> visits, LocalDate from, LocalDate to, ZoneId zone) {
        Map<LocalDate, List<SiteVisit>> byDay = visits.stream().collect(Collectors.groupingBy(
                v -> LocalDate.ofInstant(Instant.ofEpochMilli(v.getStartedAt()), zone)));
        return from.datesUntil(to.plusDays(1)).map(date -> {
            List<SiteVisit> day = byDay.getOrDefault(date, List.of());
            return new Day(date, (int) day.stream().map(SiteVisit::getVisitorId).distinct().count(), day.size());
        }).toList();
    }

    /** Counts items by label, most devices first. */
    private static <T> List<Count> count(List<T> items, Function<T, String> label, Function<T, String> visitor) {
        Map<String, List<T>> groups = new LinkedHashMap<>();
        items.forEach(i -> groups.computeIfAbsent(label.apply(i), k -> new ArrayList<>()).add(i));
        return groups.entrySet().stream()
                .map(e -> new Count(e.getKey(), e.getValue().size(),
                        (int) e.getValue().stream().map(visitor).distinct().count()))
                .sorted(Comparator.comparingInt(Count::devices).thenComparingInt(Count::count).reversed())
                .toList();
    }
}
