package com.leaderboard.backend;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<MatchComment, Long> {

    @Query("select c from MatchComment c join fetch c.match m where m.leaderboard.name = :board order by c.createdAt, c.id")
    List<MatchComment> findByBoard(@Param("board") String board);

    @Query("select c.match.leaderboard.name from MatchComment c where c.id = :id")
    Optional<String> findBoardName(@Param("id") Long id);

    @Modifying
    @Query("delete from MatchComment c where c.match.id = :matchId")
    void deleteByMatchId(@Param("matchId") Long matchId);
}
