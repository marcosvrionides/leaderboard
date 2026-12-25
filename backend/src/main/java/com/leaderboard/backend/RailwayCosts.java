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
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;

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

    /** Railway keeps usage for this long; anything older comes back as zero. */
    static final Duration HISTORY = Duration.ofDays(90);

    /** Railway limits how often usage can be asked for, and it changes slowly. */
    private static final Duration KEEP = Duration.ofMinutes(15);
    private static final Duration KEEP_FAILURE = Duration.ofMinutes(2);

    /** Dollars. limited: the period began before Railway's history does, so this only counts since then. */
    public record PeriodCosts(Instant from, boolean limited, double total, List<ServiceCost> services) {
    }

    public record ServiceCost(String name, double dollars) {
    }

    /** Dollars. projected is for the whole of this billing month. */
    public record BillingMonth(LocalDate from, LocalDate until, double soFar, double projected, double lastMonth) {
    }

    private interface Loader<T> {
        T load(Instant now) throws IOException, InterruptedException;
    }

    /** Remembers one answer. Synchronized, so opening the dashboard twice only asks Railway once. */
    private class Remembered<T> {
        private T value;
        private Object key;
        private Instant loadedAt;
        private Instant failedAt;

        /** @param wanted what the answer depends on; a different one is asked for afresh */
        synchronized T get(Object wanted, Loader<T> loader) {
            Instant now = clock.instant();
            if (!wanted.equals(key)) {
                value = null;
                failedAt = null;
                key = wanted;
            }
            if (value != null && now.isBefore(loadedAt.plus(KEEP))) {
                return value;
            }
            if (failedAt == null || !now.isBefore(failedAt.plus(KEEP_FAILURE))) {
                try {
                    value = loader.load(now);
                    loadedAt = now;
                    failedAt = null;
                    return value;
                } catch (IOException | RuntimeException e) {
                    log.warn("Couldn't get costs from Railway: {}", e.getMessage());
                    failedAt = now;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "Couldn't get costs from Railway. Try again in a few minutes.");
        }
    }

    private final ObjectMapper json;
    private final String token;
    private final String projectId;
    private final int billingDay;
    private final URI api;
    private final Clock clock;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private final Map<StatsPeriod, Remembered<PeriodCosts>> periods = new EnumMap<>(StatsPeriod.class);
    private final ReentrantLock asking = new ReentrantLock(true);
    private final Remembered<BillingMonth> billingMonth = new Remembered<>();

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
        for (StatsPeriod period : StatsPeriod.values()) {
            periods.put(period, new Remembered<>());
        }
    }

    /** Whether there's a token to ask Railway with. */
    boolean isSetUp() {
        return !token.isEmpty() && !projectId.isEmpty();
    }

    PeriodCosts during(StatsPeriod period, ZoneId zone) {
        // Periods longer than Railway's history all have the same answer, so they share one.
        StatsPeriod asked = reachesPastHistory(period.start(clock.instant().atZone(zone)), clock.instant())
                ? StatsPeriod.MAX : period;
        return periods.get(asked).get(zone, now -> loadPeriod(asked, zone, now));
    }

    BillingMonth billingMonth() {
        return billingMonth.get("", this::loadBillingMonth);
    }

    private static boolean reachesPastHistory(ZonedDateTime start, Instant now) {
        return start == null || start.toInstant().isBefore(now.minus(HISTORY));
    }

    private PeriodCosts loadPeriod(StatsPeriod period, ZoneId zone, Instant now) throws IOException, InterruptedException {
        ZonedDateTime start = period.start(now.atZone(zone));
        boolean limited = reachesPastHistory(start, now);
        Instant from = (limited ? now.minus(HISTORY) : start.toInstant()).truncatedTo(ChronoUnit.SECONDS);
        JsonNode data = ask("""
                query($project: String!, $from: DateTime!, $now: DateTime!) {
                  project(id: $project) { services { edges { node { id name } } } }
                  usage(projectId: $project, startDate: $from, endDate: $now,
                        groupBy: [SERVICE_ID], measurements: %s) {
                    measurement value tags { serviceId }
                  }
                }""".formatted(MEASUREMENTS),
                Map.of("project", projectId, "from", from.toString(), "now", now.toString()));

        Map<String, String> names = new HashMap<>();
        data.path("project").path("services").path("edges").forEach(edge ->
                names.put(edge.path("node").path("id").asString(""), edge.path("node").path("name").asString("")));
        Map<String, Double> byService = new HashMap<>();
        data.path("usage").forEach(row -> byService.merge(
                names.getOrDefault(row.path("tags").path("serviceId").asString(""), "Other"),
                dollars(row, "value"), Double::sum));
        List<ServiceCost> services = byService.entrySet().stream()
                .map(e -> new ServiceCost(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingDouble(ServiceCost::dollars).reversed())
                .toList();
        return new PeriodCosts(from, limited, total(data.path("usage"), "value"), services);
    }

    private BillingMonth loadBillingMonth(Instant now) throws IOException, InterruptedException {
        LocalDate from = periodStart(now.atZone(ZoneOffset.UTC).toLocalDate());
        LocalDate until = onBillingDay(YearMonth.from(from).plusMonths(1));
        LocalDate before = onBillingDay(YearMonth.from(from).minusMonths(1));
        JsonNode data = ask("""
                query($project: String!, $before: DateTime!, $from: DateTime!, $now: DateTime!) {
                  current: usage(projectId: $project, startDate: $from, endDate: $now, measurements: %1$s) {
                    measurement value
                  }
                  previous: usage(projectId: $project, startDate: $before, endDate: $from, measurements: %1$s) {
                    measurement value
                  }
                  estimatedUsage(projectId: $project, measurements: %1$s) { measurement estimatedValue }
                }""".formatted(MEASUREMENTS),
                Map.of("project", projectId, "before", before + "T00:00:00Z", "from", from + "T00:00:00Z",
                        "now", now.toString()));
        return new BillingMonth(from, until, total(data.path("current"), "value"),
                total(data.path("estimatedUsage"), "estimatedValue"), total(data.path("previous"), "value"));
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

    /** One at a time: Railway refuses usage queries that overlap, for minutes at a time. */
    private JsonNode ask(String query, Map<String, String> variables) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(api)
                .timeout(Duration.ofSeconds(45))
                .header("Content-Type", "application/json")
                .header("Project-Access-Token", token)
                .POST(HttpRequest.BodyPublishers.ofString(
                        json.writeValueAsString(Map.of("query", query, "variables", variables))))
                .build();
        HttpResponse<String> response;
        asking.lockInterruptibly();
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } finally {
            asking.unlock();
        }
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
