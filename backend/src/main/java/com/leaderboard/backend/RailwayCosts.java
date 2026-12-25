package com.leaderboard.backend;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.*;

/**
 * What hosting this site on Railway costs, from Railway's API.
 *
 * Uses a project token, which can only see this project. The actual bill
 * needs a token that controls the whole Railway account, which is too much to
 * keep on a public server, so amounts are worked out from what the project
 * used and Railway's listed prices.
 */
@Service
public class RailwayCosts {

    private static final Logger log = LoggerFactory.getLogger(RailwayCosts.class);
    private static final URI API = URI.create("https://backboard.railway.com/graphql/v2");

    private static final double MINUTES_PER_MONTH = 30 * 24 * 60;
    /** Dollars per unit Railway reports: vCPU-minutes, GB-minutes, and GB sent. See railway.com/pricing. */
    private static final Map<String, Double> PRICES = Map.of(
            "CPU_USAGE", 20 / MINUTES_PER_MONTH,
            "MEMORY_USAGE_GB", 10 / MINUTES_PER_MONTH,
            "DISK_USAGE_GB", 0.15 / MINUTES_PER_MONTH,
            "NETWORK_TX_GB", 0.05);
    private static final String MEASUREMENTS = "[CPU_USAGE, MEMORY_USAGE_GB, DISK_USAGE_GB, NETWORK_TX_GB]";

    /** Railway limits how often usage can be asked for, and it changes slowly. */
    private static final Duration KEEP = Duration.ofHours(1);
    private static final Duration KEEP_FAILURE = Duration.ofMinutes(2);

    /** Dollars. projected is for the whole of this billing month. */
    public record Costs(LocalDate from, LocalDate until, double soFar, double projected, double lastMonth,
                        List<ServiceCost> services, Instant checkedAt) {
    }

    public record ServiceCost(String name, double dollars) {
    }

    private final ObjectMapper json;
    private final String token;
    private final String projectId;
    private final int billingDay;
    private final URI api;
    private final Clock clock;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private Costs latest;
    private Instant failedAt;

    /** Railway sets RAILWAY_PROJECT_ID itself. billingDay is the day of the month its billing period starts. */
    @Autowired
    public RailwayCosts(ObjectMapper json, @Value("${app.railway.token:}") String token,
                        @Value("${RAILWAY_PROJECT_ID:}") String projectId,
                        @Value("${app.railway.billing-day:10}") int billingDay) {
        this(json, token, projectId, billingDay, API, Clock.systemUTC());
    }

    RailwayCosts(ObjectMapper json, String token, String projectId, int billingDay, URI api, Clock clock) {
        this.json = json;
        this.token = token.strip();
        this.projectId = projectId;
        this.billingDay = billingDay;
        this.api = api;
        this.clock = clock;
    }

    /** This billing month's costs, or empty if no token is set. Synchronized so only one request asks Railway. */
    synchronized Optional<Costs> get() {
        if (token.isEmpty() || projectId.isEmpty()) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        if (latest != null && now.isBefore(latest.checkedAt().plus(KEEP))) {
            return Optional.of(latest);
        }
        if (failedAt == null || !now.isBefore(failedAt.plus(KEEP_FAILURE))) {
            try {
                latest = load(now);
                failedAt = null;
                return Optional.of(latest);
            } catch (IOException | RuntimeException e) {
                log.warn("Couldn't get costs from Railway: {}", e.getMessage());
                failedAt = now;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        throw new ApiException(HttpStatus.BAD_GATEWAY, "Couldn't get costs from Railway. Try again in a few minutes.");
    }

    private Costs load(Instant now) throws IOException, InterruptedException {
        LocalDate from = periodStart(now.atZone(ZoneOffset.UTC).toLocalDate());
        LocalDate until = onBillingDay(YearMonth.from(from).plusMonths(1));
        LocalDate before = onBillingDay(YearMonth.from(from).minusMonths(1));
        JsonNode data = ask("""
                query($project: String!, $before: DateTime!, $from: DateTime!, $now: DateTime!) {
                  project(id: $project) { services { edges { node { id name } } } }
                  current: usage(projectId: $project, startDate: $from, endDate: $now,
                                 groupBy: [SERVICE_ID], measurements: %1$s) {
                    measurement value tags { serviceId }
                  }
                  previous: usage(projectId: $project, startDate: $before, endDate: $from, measurements: %1$s) {
                    measurement value
                  }
                  estimatedUsage(projectId: $project, measurements: %1$s) { measurement estimatedValue }
                }""".formatted(MEASUREMENTS),
                Map.of("project", projectId, "before", before + "T00:00:00Z", "from", from + "T00:00:00Z",
                        "now", now.toString()));

        Map<String, String> names = new HashMap<>();
        data.path("project").path("services").path("edges").forEach(edge ->
                names.put(edge.path("node").path("id").asString(""), edge.path("node").path("name").asString("")));
        Map<String, Double> byService = new HashMap<>();
        data.path("current").forEach(row -> byService.merge(
                names.getOrDefault(row.path("tags").path("serviceId").asString(""), "Other"),
                dollars(row, "value"), Double::sum));
        List<ServiceCost> services = byService.entrySet().stream()
                .map(e -> new ServiceCost(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingDouble(ServiceCost::dollars).reversed())
                .toList();

        return new Costs(from, until, total(data.path("current"), "value"),
                total(data.path("estimatedUsage"), "estimatedValue"), total(data.path("previous"), "value"),
                services, now);
    }

    LocalDate periodStart(LocalDate today) {
        LocalDate thisMonth = onBillingDay(YearMonth.from(today));
        return today.isBefore(thisMonth) ? onBillingDay(YearMonth.from(today).minusMonths(1)) : thisMonth;
    }

    private LocalDate onBillingDay(YearMonth month) {
        return month.atDay(Math.clamp(billingDay, 1, month.lengthOfMonth()));
    }

    private static double total(JsonNode rows, String field) {
        double sum = 0;
        for (JsonNode row : rows) {
            sum += dollars(row, field);
        }
        return sum;
    }

    private static double dollars(JsonNode row, String field) {
        return row.path(field).asDouble(0) * PRICES.getOrDefault(row.path("measurement").asString(""), 0.0);
    }

    private JsonNode ask(String query, Map<String, String> variables) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(api)
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .header("Project-Access-Token", token)
                .POST(HttpRequest.BodyPublishers.ofString(
                        json.writeValueAsString(Map.of("query", query, "variables", variables))))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("HTTP " + response.statusCode());
        }
        JsonNode body = json.readTree(response.body());
        if (body.path("errors").size() > 0) {
            throw new IOException(body.path("errors").path(0).path("message").asString("unknown error"));
        }
        return body.path("data");
    }
}
