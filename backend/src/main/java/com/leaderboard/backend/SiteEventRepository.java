package com.leaderboard.backend;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SiteEventRepository extends JpaRepository<SiteEvent, Long> {

    long countByVisitId(String visitId);

    @Query("""
            select e from SiteEvent e
            where e.visitId in (select v.id from SiteVisit v where v.startedAt >= :since)
            order by e.at, e.id""")
    List<SiteEvent> findForVisitsSince(@Param("since") long since);
}
