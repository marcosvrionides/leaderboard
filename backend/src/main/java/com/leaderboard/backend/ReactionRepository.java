package com.leaderboard.backend;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReactionRepository extends JpaRepository<MatchReaction, Long> {

    @Query("select r from MatchReaction r join fetch r.match m where m.leaderboard.name = :board")
    List<MatchReaction> findByBoard(@Param("board") String board);

    @Query("select r from MatchReaction r join fetch r.match m where m.id = :matchId")
    List<MatchReaction> findByMatch(@Param("matchId") Long matchId);

    Optional<MatchReaction> findByMatchIdAndEmojiAndDeviceId(Long matchId, String emoji, String deviceId);

    @Modifying
    @Query("delete from MatchReaction r where r.match.id = :matchId")
    void deleteByMatchId(@Param("matchId") Long matchId);
}
