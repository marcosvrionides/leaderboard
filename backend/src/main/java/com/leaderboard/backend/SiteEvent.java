package com.leaderboard.backend;

import jakarta.persistence.*;

/** Something done during a visit: a page viewed, or an action such as adding a match. */
@Entity
@Table(name = "site_events", indexes = @Index(name = "idx_site_events_visit", columnList = "visitId"))
public class SiteEvent {

    /** The {@code name} of an event that is a page view rather than an action. */
    public static final String PAGE_VIEW = "page-view";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String visitId;

    private long at;

    @Column(nullable = false, length = 40)
    private String name;

    /** The page it happened on. */
    @Column(nullable = false, length = 300)
    private String path;

    protected SiteEvent() {
    }

    SiteEvent(String visitId, long at, String name, String path) {
        this.visitId = visitId;
        this.at = at;
        this.name = name;
        this.path = path;
    }

    public String getVisitId() {
        return visitId;
    }

    public long getAt() {
        return at;
    }

    public String getName() {
        return name;
    }

    public String getPath() {
        return path;
    }
}
