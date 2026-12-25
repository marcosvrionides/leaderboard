package com.leaderboard.backend;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RailwayCostsTests {

    /** 4320 GB-minutes of memory is $1; so is 2160 vCPU-minutes. */
    private static final String REPLY = """
            {"data": {
              "project": {"services": {"edges": [{"node": {"id": "s1", "name": "backend"}},
                                                 {"node": {"id": "s2", "name": "Postgres"}}]}},
              "usage": [
                {"measurement": "MEMORY_USAGE_GB", "value": 4320, "tags": {"serviceId": "s2"}},
                {"measurement": "MEMORY_USAGE_GB", "value": 4320, "tags": {"serviceId": "s1"}},
                {"measurement": "CPU_USAGE", "value": 2160, "tags": {"serviceId": "s1"}},
                {"measurement": "NETWORK_TX_GB", "value": 10, "tags": {"serviceId": "deleted"}}],
              "current": [{"measurement": "MEMORY_USAGE_GB", "value": 8640}],
              "previous": [{"measurement": "MEMORY_USAGE_GB", "value": 17280}],
              "estimatedUsage": [{"measurement": "MEMORY_USAGE_GB", "estimatedValue": 21600}]}}""";

    private HttpServer server;
    private final List<String> requests = Collections.synchronizedList(new ArrayList<>());
    private final AtomicInteger atOnce = new AtomicInteger();
    private final AtomicInteger mostAtOnce = new AtomicInteger();
    private volatile long delay;
    private volatile String reply = REPLY;
    private Instant now = Instant.parse("2026-12-25T10:00:00Z");

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", exchange -> {
            mostAtOnce.accumulateAndGet(atOnce.incrementAndGet(), Math::max);
            requests.add(exchange.getRequestHeaders().getFirst("Project-Access-Token") + " "
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            try {
                Thread.sleep(delay);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            atOnce.decrementAndGet();
            byte[] body = reply.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private RailwayCosts costs(String token) {
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenAnswer(inv -> now);
        return new RailwayCosts(JsonMapper.builder().build(), token, "project-1", 10,
                URI.create("http://127.0.0.1:" + server.getAddress().getPort()), clock);
    }

    @Test
    void addsUpWhatThePeriodCost() {
        RailwayCosts.PeriodCosts c = costs("secret").during(StatsPeriod.THIS_MONTH, ZoneId.of("Europe/Athens"));
        // Midnight in Athens is 22:00 UTC the day before.
        assertEquals(Instant.parse("2026-11-30T22:00:00Z"), c.from());
        assertFalse(c.limited());
        assertEquals(3.5, c.total(), 0.001);
        assertEquals(List.of("backend", "Postgres", "Other"),
                c.services().stream().map(RailwayCosts.ServiceCost::name).toList());
        assertEquals(2, c.services().get(0).dollars(), 0.001);
        assertTrue(requests.get(0).startsWith("secret "));
        assertTrue(requests.get(0).contains("2026-11-30T22:00:00Z"));
    }

    @Test
    void longPeriodsOnlyGoBackAsFarAsRailwayDoes() {
        RailwayCosts costs = costs("secret");
        for (StatsPeriod period : List.of(StatsPeriod.THIS_YEAR, StatsPeriod.PAST_YEAR, StatsPeriod.MAX)) {
            RailwayCosts.PeriodCosts c = costs.during(period, ZoneOffset.UTC);
            assertTrue(c.limited(), period.name());
            assertEquals(now.minus(RailwayCosts.HISTORY), c.from());
        }
        assertEquals(1, requests.size());
    }

    @Test
    void addsUpTheBillingMonth() {
        RailwayCosts.BillingMonth c = costs("secret").billingMonth();
        assertEquals(LocalDate.of(2026, 12, 10), c.from());
        assertEquals(LocalDate.of(2027, 1, 10), c.until());
        assertEquals(2, c.soFar(), 0.001);
        assertEquals(5, c.projected(), 0.001);
        assertEquals(4, c.lastMonth(), 0.001);
        assertTrue(requests.get(0).contains("2026-11-10T00:00:00Z"));
    }

    @Test
    void remembersEachPeriodForAWhile() {
        RailwayCosts costs = costs("secret");
        costs.during(StatsPeriod.TODAY, ZoneOffset.UTC);
        now = now.plus(Duration.ofMinutes(14));
        costs.during(StatsPeriod.TODAY, ZoneOffset.UTC);
        assertEquals(1, requests.size());
        costs.during(StatsPeriod.PAST_WEEK, ZoneOffset.UTC);
        costs.during(StatsPeriod.TODAY, ZoneId.of("Asia/Tokyo"));
        assertEquals(3, requests.size());
        now = now.plus(Duration.ofMinutes(16));
        costs.during(StatsPeriod.TODAY, ZoneId.of("Asia/Tokyo"));
        assertEquals(4, requests.size());
    }

    @Test
    void asksRailwayOneThingAtATime() throws Exception {
        delay = 100;
        RailwayCosts costs = costs("secret");
        try (var pool = Executors.newFixedThreadPool(4)) {
            List<Callable<Object>> jobs = List.of(costs::billingMonth,
                    () -> costs.during(StatsPeriod.TODAY, ZoneOffset.UTC),
                    () -> costs.during(StatsPeriod.PAST_WEEK, ZoneOffset.UTC),
                    () -> costs.during(StatsPeriod.MAX, ZoneOffset.UTC));
            for (var done : pool.invokeAll(jobs)) {
                done.get();
            }
        }
        assertEquals(4, requests.size());
        assertEquals(1, mostAtOnce.get());
    }

    @Test
    void failuresAreReportedAndNotRetriedStraightAway() {
        reply = "{\"errors\": [{\"message\": \"Not Authorized\"}], \"data\": null}";
        RailwayCosts costs = costs("secret");
        assertThrows(ApiException.class, costs::billingMonth);
        assertThrows(ApiException.class, costs::billingMonth);
        assertEquals(1, requests.size());
        reply = REPLY;
        now = now.plus(Duration.ofMinutes(3));
        assertNotNull(costs.billingMonth());
    }

    @Test
    void billingPeriodsStartOnTheBillingDay() {
        RailwayCosts costs = costs("secret");
        assertEquals(LocalDate.of(2026, 12, 10), costs.periodStart(LocalDate.of(2027, 1, 9)));
        assertEquals(LocalDate.of(2027, 1, 10), costs.periodStart(LocalDate.of(2027, 1, 10)));
    }

    @Test
    void onlyTheOwnerSeesCosts() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new CostsController(costs("secret"), new OwnerAccess("correct horse battery")))
                .setControllerAdvice(new ApiExceptionHandler()).build();
        for (String path : List.of("/api/admin/costs", "/api/admin/costs/billing-month")) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
        }
        assertTrue(requests.isEmpty());
        String password = Base64.getEncoder().encodeToString("correct horse battery".getBytes(StandardCharsets.UTF_8));
        mvc.perform(get("/api/admin/costs").param("period", "today").header("X-Admin-Password", password))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.services[0].name").value("backend"));
        mvc.perform(get("/api/admin/costs").param("period", "fortnight").header("X-Admin-Password", password))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/costs/billing-month").header("X-Admin-Password", password))
                .andExpect(jsonPath("$.from").value("2026-12-10"));

        var withoutToken = MockMvcBuilders.standaloneSetup(new CostsController(costs(""), new OwnerAccess("correct horse battery"))).build();
        withoutToken.perform(get("/api/admin/costs").header("X-Admin-Password", password))
                .andExpect(status().isNoContent());
    }
}
