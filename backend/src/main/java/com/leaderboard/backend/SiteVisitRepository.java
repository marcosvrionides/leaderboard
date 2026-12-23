package com.leaderboard.backend;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Set;

public interface SiteVisitRepository extends JpaRepository<SiteVisit, String> {

    List<SiteVisit> findByStartedAtGreaterThanEqualOrderByStartedAtDesc(long since);

    @Query("select distinct v.visitorId from SiteVisit v where v.startedAt < :since")
    Set<String> findVisitorsBefore(@Param("since") long since);

    /** Starts a visit. Does nothing if it already exists, so simultaneous reports can't clash. */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into site_visits (id, visitor_id, started_at, last_seen_at, active_seconds,
                                     country, time_zone, source, device, browser, os)
            values (:#{#v.id}, :#{#v.visitorId}, :#{#v.startedAt}, :#{#v.lastSeenAt}, 0,
                    :#{#v.country}, :#{#v.timeZone}, :#{#v.source}, :#{#v.device}, :#{#v.browser}, :#{#v.os})
            on conflict (id) do nothing
            """)
    void insertIfNew(@Param("v") SiteVisit visit);

    /** Adds time to a visit. Returns 0 if the visit isn't this visitor's. */
    @Modifying
    @Query("""
            update SiteVisit v set v.activeSeconds = v.activeSeconds + :seconds, v.lastSeenAt = :now
            where v.id = :id and v.visitorId = :visitorId""")
    int addTime(@Param("id") String id, @Param("visitorId") String visitorId,
                @Param("seconds") long seconds, @Param("now") long now);
}
