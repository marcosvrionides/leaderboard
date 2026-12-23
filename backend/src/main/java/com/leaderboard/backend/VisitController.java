package com.leaderboard.backend;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Base64;
import java.util.List;

/**
 * Usage statistics: the site reports visits here, and the owner reads them
 * back with the password in {@code app.admin.password}.
 */
@RestController
@RequestMapping("/api")
public class VisitController {

    private static final Logger log = LoggerFactory.getLogger(VisitController.class);

    /** Long enough that guessing over the network is hopeless. */
    static final int MIN_PASSWORD_LENGTH = 12;
    private static final int MAX_REPORT_LENGTH = 10_000;

    private final VisitService service;
    private final SiteVisitRepository visits;
    private final SiteEventRepository events;
    private final ObjectMapper json;
    private final String adminPassword;

    public VisitController(VisitService service, SiteVisitRepository visits, SiteEventRepository events,
                           ObjectMapper json, @Value("${app.admin.password:}") String adminPassword) {
        this.service = service;
        this.visits = visits;
        this.events = events;
        this.json = json;
        this.adminPassword = adminPassword;
        if (!isSetUp()) {
            log.warn("The usage dashboard is off: set app.admin.password (APP_ADMIN_PASSWORD) to at least {} plain (ASCII) characters.",
                    MIN_PASSWORD_LENGTH);
        }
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
        requireOwner(password);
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

    /**
     * Accented letters are refused because servers without a locale set (most
     * containers) garble them in environment variables, so no login would work.
     */
    private boolean isSetUp() {
        return adminPassword.length() >= MIN_PASSWORD_LENGTH
                && adminPassword.chars().allMatch(c -> c >= ' ' && c <= '~');
    }

    private void requireOwner(String password) {
        if (!isSetUp()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The dashboard isn't set up yet. Set APP_ADMIN_PASSWORD (at least " + MIN_PASSWORD_LENGTH
                            + " unaccented letters, numbers or symbols) on the server and restart it.");
        }
        // Headers can only carry Latin-1 reliably, so the site sends the password as Base64 of its UTF-8 bytes.
        if (password == null || !MessageDigest.isEqual(
                password.getBytes(StandardCharsets.UTF_8), encoded(adminPassword))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "That's not the dashboard password.");
        }
    }

    private static byte[] encoded(String password) {
        return Base64.getEncoder().encode(password.getBytes(StandardCharsets.UTF_8));
    }
}
