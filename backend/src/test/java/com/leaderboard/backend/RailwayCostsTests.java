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
import java.util.List;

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
              "current": [
                {"measurement": "MEMORY_USAGE_GB", "value": 4320, "tags": {"serviceId": "s2"}},
                {"measurement": "MEMORY_USAGE_GB", "value": 4320, "tags": {"serviceId": "s1"}},
                {"measurement": "CPU_USAGE", "value": 2160, "tags": {"serviceId": "s1"}},
                {"measurement": "NETWORK_TX_GB", "value": 10, "tags": {"serviceId": "deleted"}}],
              "previous": [{"measurement": "MEMORY_USAGE_GB", "value": 17280}],
              "estimatedUsage": [{"measurement": "MEMORY_USAGE_GB", "estimatedValue": 21600}]}}""";

    private HttpServer server;
    private final List<String> requests = new ArrayList<>();
    private volatile String reply = REPLY;
    private Instant now = Instant.parse("2026-12-25T10:00:00Z");

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.add(exchange.getRequestHeaders().getFirst("Project-Access-Token") + " "
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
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
    void addsUpWhatTheProjectUsed() {
        RailwayCosts.Costs c = costs("secret").get().orElseThrow();
        assertEquals(LocalDate.of(2026, 12, 10), c.from());
        assertEquals(LocalDate.of(2027, 1, 10), c.until());
        assertEquals(3.5, c.soFar(), 0.001);
        assertEquals(5, c.projected(), 0.001);
        assertEquals(4, c.lastMonth(), 0.001);
        assertEquals(List.of("backend", "Postgres", "Other"),
                c.services().stream().map(RailwayCosts.ServiceCost::name).toList());
        assertEquals(2, c.services().get(0).dollars(), 0.001);
        assertTrue(requests.get(0).startsWith("secret "));
        assertTrue(requests.get(0).contains("2026-11-10T00:00:00Z"));
    }

    @Test
    void asksRailwayAtMostOnceAnHour() {
        RailwayCosts costs = costs("secret");
        costs.get();
        now = now.plus(Duration.ofMinutes(59));
        costs.get();
        assertEquals(1, requests.size());
        now = now.plus(Duration.ofMinutes(2));
        costs.get();
        assertEquals(2, requests.size());
    }

    @Test
    void failuresAreReportedAndNotRetriedStraightAway() {
        reply = "{\"errors\": [{\"message\": \"Not Authorized\"}], \"data\": null}";
        RailwayCosts costs = costs("secret");
        assertThrows(ApiException.class, costs::get);
        assertThrows(ApiException.class, costs::get);
        assertEquals(1, requests.size());
        reply = REPLY;
        now = now.plus(Duration.ofMinutes(3));
        assertTrue(costs.get().isPresent());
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
        mvc.perform(get("/api/admin/costs")).andExpect(status().isUnauthorized());
        assertTrue(requests.isEmpty());
        String password = Base64.getEncoder().encodeToString("correct horse battery".getBytes(StandardCharsets.UTF_8));
        mvc.perform(get("/api/admin/costs").header("X-Admin-Password", password))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-12-10"));

        var withoutToken = MockMvcBuilders.standaloneSetup(new CostsController(costs(""), new OwnerAccess("correct horse battery"))).build();
        withoutToken.perform(get("/api/admin/costs").header("X-Admin-Password", password))
                .andExpect(status().isNoContent());
    }
}
