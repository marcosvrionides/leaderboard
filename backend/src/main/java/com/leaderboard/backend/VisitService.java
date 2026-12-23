package com.leaderboard.backend;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Records what the site reports about a visit. Anyone can call this, so
 * nothing in a report is trusted: values are checked, shortened and capped.
 */
@Service
public class VisitService {

    /** Reports arrive about every 15 seconds; anything much longer isn't real. */
    static final long MAX_SECONDS_PER_REPORT = 60;
    static final int MAX_EVENTS_PER_REPORT = 20;
    static final int MAX_EVENTS_PER_VISIT = 1000;

    private static final Pattern ID = Pattern.compile("[A-Za-z0-9-]{8,64}");
    private static final Pattern EVENT_NAME = Pattern.compile("[a-z-]{1,40}");
    private static final Pattern TIME_ZONE = Pattern.compile("[A-Za-z0-9_+/-]{1,64}");
    private static final Pattern SOURCE = Pattern.compile("[A-Za-z0-9.:-]{1,100}");

    public record Event(String name, String path) {
    }

    public record Report(String visitId, String visitorId, String timeZone, String source, boolean touch,
                         long activeSeconds, List<Event> events) {
    }

    private final SiteVisitRepository visits;
    private final SiteEventRepository events;

    public VisitService(SiteVisitRepository visits, SiteEventRepository events) {
        this.visits = visits;
        this.events = events;
    }

    @Transactional
    public void record(Report report, String userAgent, long now) {
        if (UserAgent.isBot(userAgent) || !matches(ID, report.visitId()) || !matches(ID, report.visitorId())) {
            return;
        }
        String timeZone = matches(TIME_ZONE, report.timeZone()) ? report.timeZone() : null;
        String source = matches(SOURCE, report.source()) ? report.source() : null;
        UserAgent agent = UserAgent.parse(userAgent, report.touch());
        visits.insertIfNew(new SiteVisit(report.visitId(), report.visitorId(), now, now, 0,
                TimeZoneCountries.countryOf(timeZone), timeZone, source,
                agent.device(), agent.browser(), agent.os()));

        long seconds = Math.clamp(report.activeSeconds(), 0, MAX_SECONDS_PER_REPORT);
        if (visits.addTime(report.visitId(), report.visitorId(), seconds, now) == 0) {
            return; // someone else's visit
        }

        List<SiteEvent> valid = report.events() == null ? List.of() : report.events().stream()
                .filter(e -> e != null && matches(EVENT_NAME, e.name()) && e.path() != null && e.path().startsWith("/"))
                .limit(MAX_EVENTS_PER_REPORT)
                .map(e -> new SiteEvent(report.visitId(), now, e.name(), clean(e.path())))
                .toList();
        if (!valid.isEmpty() && events.countByVisitId(report.visitId()) < MAX_EVENTS_PER_VISIT) {
            events.saveAll(valid);
        }
    }

    private static boolean matches(Pattern pattern, String value) {
        return value != null && pattern.matcher(value).matches();
    }

    /** Postgres can't store NUL characters, and the column holds 300. */
    private static String clean(String path) {
        String clean = path.replace("\0", "");
        return clean.length() > 300 ? clean.substring(0, 300) : clean;
    }
}
