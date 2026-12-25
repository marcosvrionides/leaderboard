package com.leaderboard.backend;

import org.springframework.data.domain.Limit;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

/**
 * Usage statistics: the site reports visits here, and the owner reads them
 * back with their password (see {@link OwnerAccess}).
 */
@RestController
@RequestMapping("/api")
public class VisitController {

    private static final int MAX_REPORT_LENGTH = 10_000;

    private final VisitService service;
    private final SiteVisitRepository visits;
    private final SiteEventRepository events;
    private final ObjectMapper json;
    private final OwnerAccess owner;

    public VisitController(VisitService service, SiteVisitRepository visits, SiteEventRepository events,
                           ObjectMapper json, OwnerAccess owner) {
        this.service = service;
        this.visits = visits;
        this.events = events;
        this.json = json;
        this.owner = owner;
    }

    /**
     * Takes JSON sent as plain text: browsers then skip the CORS preflight,
     * which would double the requests and fail while a page is closing.
     */
    @PostMapping("/visits")
    public ResponseEntity<Void> report(@RequestBody String body,
                                       @RequestHeader(value = "User-Agent", required = false) String userAgent) {
        if (body.length() > MAX_REPORT_LENGTH) {
            return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).build();
        }
        VisitService.Report report;
        try {
            report = json.readValue(body, VisitService.Report.class);
        } catch (JacksonException e) {
            return ResponseEntity.badRequest().build();
        }
        if (report == null) {
            return ResponseEntity.badRequest().build();
        }
        service.record(report, userAgent, System.currentTimeMillis());
        return ResponseEntity.noContent().build();
    }

    /** Statistics for a {@link StatsPeriod}, in the owner's time zone. */
    @GetMapping("/admin/stats")
    public ResponseEntity<UsageStats> stats(
            @RequestHeader(value = "X-Admin-Password", required = false) String password,
            @RequestParam(defaultValue = "past-month") String period,
            @RequestParam(defaultValue = "UTC") String timeZone) {
        owner.require(password);
        StatsPeriod chosen = StatsPeriod.parse(period)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "That's not a period the dashboard knows."));
        ZoneId zone;
        try {
            zone = ZoneId.of(timeZone);
        } catch (DateTimeException e) {
            zone = ZoneOffset.UTC;
        }
        ZonedDateTime now = ZonedDateTime.now(zone);
        ZonedDateTime from = chosen.start(now);
        long since = from == null ? 0 : from.toInstant().toEpochMilli();
        List<SiteVisit> found = visits.findByStartedAtGreaterThanEqualOrderByStartedAtDesc(since);
        if (from == null) {
            from = found.isEmpty() ? now : Instant.ofEpochMilli(found.getLast().getStartedAt()).atZone(zone);
        }
        List<String> recent = found.stream().limit(UsageStats.MAX_RECENT_VISITS).map(SiteVisit::getId).toList();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(UsageStats.of(found, visits.findVisitorsBefore(since),
                        events.countPages(since, Limit.of(UsageStats.MAX_PAGES)), events.countActions(since),
                        events.findForVisits(recent), from, now, chosen.barSize(from, now)));
    }
}
