package com.leaderboard.backend;

import jakarta.persistence.*;

/**
 * One visit to the site by one device. A device is a random id kept in the
 * browser; no IP address or anything else that names a person is stored.
 */
@Entity
@Table(name = "site_visits", indexes = {
        @Index(name = "idx_site_visits_started", columnList = "startedAt"),
        @Index(name = "idx_site_visits_visitor", columnList = "visitorId")})
public class SiteVisit {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, length = 64)
    private String visitorId;

    private long startedAt;

    private long lastSeenAt;

    /** Time the page was on screen and in use, not just open in a tab. */
    private long activeSeconds;

    /** ISO country code worked out from the browser's time zone, if known. */
    @Column(length = 2)
    private String country;

    @Column(length = 64)
    private String timeZone;

    /** The site they came from (host name only), "share-link", or null. */
    @Column(length = 100)
    private String source;

    @Column(length = 20)
    private String device;

    @Column(length = 30)
    private String browser;

    @Column(length = 20)
    private String os;

    protected SiteVisit() {
    }

    SiteVisit(String id, String visitorId, long startedAt, long lastSeenAt, long activeSeconds, String country,
              String timeZone, String source, String device, String browser, String os) {
        this.id = id;
        this.visitorId = visitorId;
        this.startedAt = startedAt;
        this.lastSeenAt = lastSeenAt;
        this.activeSeconds = activeSeconds;
        this.country = country;
        this.timeZone = timeZone;
        this.source = source;
        this.device = device;
        this.browser = browser;
        this.os = os;
    }

    public String getId() {
        return id;
    }

    public String getVisitorId() {
        return visitorId;
    }

    public long getStartedAt() {
        return startedAt;
    }

    public long getLastSeenAt() {
        return lastSeenAt;
    }

    public long getActiveSeconds() {
        return activeSeconds;
    }

    public String getCountry() {
        return country;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public String getSource() {
        return source;
    }

    public String getDevice() {
        return device;
    }

    public String getBrowser() {
        return browser;
    }

    public String getOs() {
        return os;
    }
}
