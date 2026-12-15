package com.leaderboard.backend;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Calls Stripe's REST API directly (form-encoded requests, JSON responses). */
@Component
public class HttpStripeClient implements StripeClient {

    private static final Logger log = LoggerFactory.getLogger(HttpStripeClient.class);
    private static final String API = "https://api.stripe.com/v1/";

    private final BillingSettings settings;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper json = JsonMapper.builder().build();

    public HttpStripeClient(BillingSettings settings) {
        this.settings = settings;
    }

    @Override
    public String createCheckoutSession(Map<String, String> params) {
        return post("checkout/sessions", params).path("url").asString();
    }

    @Override
    public String createPortalSession(String customerId, String returnUrl) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("customer", customerId);
        params.put("return_url", returnUrl);
        return post("billing_portal/sessions", params).path("url").asString();
    }

    private JsonNode post(String path, Map<String, String> params) {
        String form = params.entrySet().stream()
                .map(e -> enc(e.getKey()) + "=" + enc(e.getValue()))
                .collect(Collectors.joining("&"));
        HttpRequest request = HttpRequest.newBuilder(URI.create(API + path))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + settings.secretKey())
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode body = json.readTree(response.body());
            if (response.statusCode() / 100 != 2) {
                log.warn("Stripe {} failed ({}): {}", path, response.statusCode(),
                        body.path("error").path("message").asString());
                throw unavailable();
            }
            return body;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable();
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Stripe {} failed: {}", path, e.toString());
            throw unavailable();
        }
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.BAD_GATEWAY, "Payments aren't available right now. Please try again later.");
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
