package com.leaderboard.backend;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface SiteEventRepository extends JpaRepository<SiteEvent, Long> {

    long countByVisitId(String visitId);

    @Query("select e from SiteEvent e where e.visitId in :visitIds order by e.at, e.id")
    List<SiteEvent> findForVisits(@Param("visitIds") Collection<String> visitIds);

    /** Views of each page during visits since then, most viewed first. */
    @Query("""
            select new com.leaderboard.backend.UsageStats$Count(e.path, count(e), count(distinct v.visitorId))
            from SiteEvent e join SiteVisit v on v.id = e.visitId
            where v.startedAt >= :since and e.name = 'page-view'
            group by e.path order by count(e) desc, e.path""")
    List<UsageStats.Count> countPages(@Param("since") long since, Limit limit);

    /** Each kind of action taken during visits since then, most frequent first. */
    @Query("""
            select new com.leaderboard.backend.UsageStats$Count(e.name, count(e), count(distinct v.visitorId))
            from SiteEvent e join SiteVisit v on v.id = e.visitId
            where v.startedAt >= :since and e.name <> 'page-view'
            group by e.name order by count(e) desc, e.name""")
    List<UsageStats.Count> countActions(@Param("since") long since);
}
