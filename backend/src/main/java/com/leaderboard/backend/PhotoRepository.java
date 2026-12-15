package com.leaderboard.backend;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Match photos. Feed queries use {@link PhotoInfo} so image bytes aren't loaded. */
public interface PhotoRepository extends JpaRepository<MatchPhoto, String> {

    @Query("select new com.leaderboard.backend.PhotoInfo(p.id, p.match.id, p.width, p.height, p.createdAt) "
            + "from MatchPhoto p where p.match.leaderboard.name = :board order by p.createdAt")
    List<PhotoInfo> findInfoByBoard(@Param("board") String board);

    long countByMatchId(Long matchId);

    long countByMatchLeaderboardName(String board);

    /** Photos stored before the size limit was lowered. */
    @Query("select p.id from MatchPhoto p where p.width > :max or p.height > :max")
    List<String> findIdsLargerThan(@Param("max") int max);

    @Query("select p.match.leaderboard.name from MatchPhoto p where p.id = :id")
    Optional<String> findBoardName(@Param("id") String id);

    @Modifying
    @Query("delete from MatchPhoto p where p.match.id = :matchId")
    void deleteByMatchId(@Param("matchId") Long matchId);
}
