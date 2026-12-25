package com.leaderboard.backend;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class VisitTests {

    private static final String PASSWORD = "correct horse battery";
    private static final String IPHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 "
            + "(KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1";
    private static final String MAC_CHROME = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36";

    private SiteVisitRepository visits;
    private SiteEventRepository events;

    @BeforeEach
    void setUp() {
        visits = mock(SiteVisitRepository.class);
        events = mock(SiteEventRepository.class);
        when(visits.addTime(any(), any(), anyLong(), anyLong())).thenReturn(1);
    }

    private MockMvc mvc(String adminPassword) {
        return MockMvcBuilders.standaloneSetup(new VisitController(new VisitService(visits, events), visits, events,
                JsonMapper.builder().build(), new OwnerAccess(adminPassword))).setControllerAdvice(new ApiExceptionHandler()).build();
    }

    private static String encode(String password) {
        return Base64.getEncoder().encodeToString(password.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void statsNeedTheOwnersPassword() throws Exception {
        MockMvc mvc = mvc(PASSWORD);
        mvc.perform(get("/api/admin/stats")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/stats").header("X-Admin-Password", encode("wrong password")))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(visits, events);
        mvc.perform(get("/api/admin/stats").header("X-Admin-Password", encode(PASSWORD)).param("period", "past-week"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.barSize").value("day"))
                .andExpect(jsonPath("$.timeline.length()").value(7));
    }

    @Test
    void statsStayOffWithoutAUsablePassword() throws Exception {
        for (String configured : List.of("", "short", "accented pässword")) {
            mvc(configured).perform(get("/api/admin/stats").header("X-Admin-Password", encode(configured)))
                    .andExpect(status().isServiceUnavailable());
        }
        verifyNoInteractions(visits, events);
    }

    @Test
    void recordsAVisit() throws Exception {
        mvc(PASSWORD).perform(post("/api/visits").contentType("text/plain").header("User-Agent", IPHONE).content("""
                {"visitId":"visit-0001","visitorId":"device-0001","timeZone":"Asia/Calcutta","source":"wa.me",
                 "touch":true,"activeSeconds":15,"events":[{"name":"page-view","path":"/"}]}"""))
                .andExpect(status().isNoContent());
        ArgumentCaptor<SiteVisit> visit = ArgumentCaptor.forClass(SiteVisit.class);
        verify(visits).insertIfNew(visit.capture());
        assertEquals("IN", visit.getValue().getCountry());
        assertEquals("Phone", visit.getValue().getDevice());
        assertEquals("Safari", visit.getValue().getBrowser());
        verify(visits).addTime(eq("visit-0001"), eq("device-0001"), eq(15L), anyLong());
        verify(events).saveAll(argThat(saved -> ((List<?>) saved).size() == 1));
    }

    @Test
    void rejectsJunkReports() throws Exception {
        MockMvc mvc = mvc(PASSWORD);
        for (String body : List.of("not json", "null")) {
            mvc.perform(post("/api/visits").contentType("text/plain").header("User-Agent", IPHONE).content(body))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/visits").contentType("text/plain").header("User-Agent", IPHONE)
                .content("x".repeat(20_000))).andExpect(status().isContentTooLarge());
        verifyNoInteractions(visits, events);
    }

    private VisitService.Report report(long seconds, List<VisitService.Event> happened) {
        return new VisitService.Report("visit-0001", "device-0001", null, "<script>", false, seconds, happened);
    }

    @Test
    void capsAndCleansWhatIsReported() {
        VisitService service = new VisitService(visits, events);
        service.record(report(999_999, List.of(
                new VisitService.Event("page-view", "/" + "x".repeat(500)),
                new VisitService.Event("NOT VALID", "/"),
                new VisitService.Event("page-view", "javascript:alert(1)"))), MAC_CHROME, 1);
        verify(visits).insertIfNew(argThat(v -> v.getSource() == null && v.getCountry() == null));
        verify(visits).addTime("visit-0001", "device-0001", 60, 1);
        verify(events).saveAll(argThat(saved -> {
            List<?> list = (List<?>) saved;
            return list.size() == 1 && ((SiteEvent) list.get(0)).getPath().length() == 300;
        }));
    }

    @Test
    void ignoresBotsAndOtherPeoplesVisits() {
        VisitService service = new VisitService(visits, events);
        List<VisitService.Event> view = List.of(new VisitService.Event("page-view", "/"));
        service.record(report(5, view), "Mozilla/5.0 (compatible; Googlebot/2.1)", 1);
        service.record(report(5, view), null, 1);
        verifyNoInteractions(visits, events);

        when(visits.addTime(any(), any(), anyLong(), anyLong())).thenReturn(0);
        service.record(report(5, view), MAC_CHROME, 1);
        verify(events, never()).saveAll(any());
    }

    @Test
    void readsUserAgents() {
        assertEquals(new UserAgent("Computer", "Chrome", "macOS"), UserAgent.parse(MAC_CHROME, false));
        assertEquals(new UserAgent("Tablet", "Chrome", "iOS"), UserAgent.parse(MAC_CHROME, true));
        assertEquals(new UserAgent("Phone", "Safari", "iOS"), UserAgent.parse(IPHONE, true));
    }

    private static SiteVisit visit(String id, String visitor, ZonedDateTime at, long seconds, String country) {
        long ms = at.toInstant().toEpochMilli();
        return new SiteVisit(id, visitor, ms, ms, seconds, country, null, null, "Phone", "Safari", "iOS");
    }

    @Test
    void summarisesThePeriod() {
        ZoneId zone = ZoneId.of("America/New_York");
        ZonedDateTime from = LocalDate.of(2026, 3, 1).atStartOfDay(zone);
        // 23:30 in New York is already the next day in UTC.
        ZonedDateTime late = from.withHour(23).withMinute(30);
        List<SiteVisit> newestFirst = List.of(
                visit("v3", "returning", late.plusDays(2), 10, null),
                visit("v2", "newcomer", late.plusHours(1), 50, "GB"),
                visit("v1", "newcomer", late, 30, "GB"));
        List<UsageStats.Count> actions = List.of(new UsageStats.Count("match-added", 2, 1));
        List<SiteEvent> happened = List.of(
                new SiteEvent("v1", 1, "page-view", "/"),
                new SiteEvent("v1", 2, "match-added", "/leaderboard/Pool"));

        UsageStats s = UsageStats.of(newestFirst, Set.of("returning"), List.of(), actions, happened,
                from, late.plusDays(2), ChronoUnit.DAYS);

        assertEquals(2, s.devices());
        assertEquals(1, s.newDevices());
        assertEquals(3, s.visits());
        assertEquals(30, s.averageVisitSeconds());
        assertEquals(2, s.actionCount());
        assertEquals(List.of(1, 1, 1), s.timeline().stream().map(UsageStats.Bar::devices).toList());
        assertEquals(new UsageStats.Count("GB", 2, 1), s.countries().get(0));
        assertEquals(List.of(false, false, true), s.recentVisits().stream().map(UsageStats.Visit::newDevice).toList());
        assertEquals(2, s.recentVisits().get(2).events().size());
    }

    @Test
    void periodsStartWhereTheirNamesSay() {
        // A Wednesday afternoon.
        ZonedDateTime now = ZonedDateTime.of(2026, 12, 23, 15, 45, 0, 0, ZoneId.of("Europe/London"));
        Map<String, String> starts = Map.of(
                "today", "2026-12-23T00:00", "past-24-hours", "2026-12-22T15:45",
                "this-week", "2026-12-21T00:00", "past-week", "2026-12-17T00:00",
                "this-month", "2026-12-01T00:00", "past-month", "2026-11-24T00:00",
                "this-year", "2026-01-01T00:00", "past-year", "2025-12-24T00:00");
        starts.forEach((name, start) -> assertEquals(start,
                StatsPeriod.parse(name).orElseThrow().start(now).toLocalDateTime().toString(), name));
        assertNull(StatsPeriod.parse("max").orElseThrow().start(now));
        assertTrue(StatsPeriod.parse("fortnight").isEmpty());
    }

    private static int bars(ZonedDateTime from, ZonedDateTime to, ChronoUnit size) {
        return UsageStats.of(List.of(), Set.of(), List.of(), List.of(), List.of(), from, to, size).timeline().size();
    }

    @Test
    void chartsByHourDayOrMonthToSuitThePeriod() {
        ZoneId zone = ZoneId.of("Europe/London");
        ZonedDateTime january = ZonedDateTime.of(2026, 1, 20, 12, 0, 0, 0, zone);
        ZonedDateTime december = january.withMonth(12);
        assertEquals(ChronoUnit.HOURS, StatsPeriod.TODAY.barSize(january, january));
        assertEquals(ChronoUnit.DAYS, StatsPeriod.THIS_YEAR.barSize(january.withDayOfYear(1), january));
        assertEquals(ChronoUnit.MONTHS, StatsPeriod.THIS_YEAR.barSize(december.withDayOfYear(1), december));

        assertEquals(12, bars(december.withDayOfYear(1), december, ChronoUnit.MONTHS));
        // Starting on the 31st must not skip the shorter months after it.
        assertEquals(4, bars(january.withDayOfMonth(31), january.withMonth(4), ChronoUnit.MONTHS));
        // The clocks go forward on 29 March 2026: that day has 23 hours.
        ZonedDateTime spring = LocalDate.of(2026, 3, 29).atStartOfDay(zone);
        assertEquals(23, bars(spring, spring.withHour(23), ChronoUnit.HOURS));
    }
}
