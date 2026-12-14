package com.leaderboard.backend;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchRepository matchRepository;
    private final LeaderboardRepository leaderboardRepository;
    private final PasswordEncoder passwordEncoder;
    private final PlayerService playerService;
    private final TournamentService tournamentService;
    private final SocialService socialService;

    public MatchController(MatchRepository matchRepository,
                            LeaderboardRepository leaderboardRepository,
                            PasswordEncoder passwordEncoder,
                            PlayerService playerService,
                            TournamentService tournamentService,
                            SocialService socialService) {
        this.matchRepository = matchRepository;
        this.leaderboardRepository = leaderboardRepository;
        this.passwordEncoder = passwordEncoder;
        this.playerService = playerService;
        this.tournamentService = tournamentService;
        this.socialService = socialService;
    }

    @GetMapping("/leaderboard/{leaderboardName}")
    public List<Match> getByLeaderboard(@PathVariable String leaderboardName) {
        return matchRepository.findByLeaderboardName(leaderboardName);
    }

    @PostMapping
    public Match create(
            @Valid @RequestBody Match match,
            @RequestHeader("X-Leaderboard-Password") String password) {
        if (match.getLeaderboard() == null || match.getLeaderboard().getName() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A target leaderboard is required");
        }

        String leaderboardName = match.getLeaderboard().getName();
        Leaderboard leaderboard = leaderboardRepository.findById(leaderboardName)
                .orElseThrow(() -> new LeaderboardNotFoundException(leaderboardName));

        if (!passwordEncoder.matches(password, leaderboard.getPassword())) {
            throw new InvalidLeaderboardPasswordException();
        }

        // Attach the managed entity (rather than the transient one deserialized
        // from the request body) so the relationship persists correctly.
        match.setLeaderboard(leaderboard);
        match.getParticipants().forEach(p -> p.setMatch(match));
        match.setSeason(leaderboard.getCurrentSeason());
        // "marcos " joins the existing "Marcos" instead of becoming a new player.
        playerService.applyCanonicalNames(leaderboardName, match.getParticipants());
        return matchRepository.save(match);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @RequestHeader("X-Leaderboard-Password") String password) {
        Match match = matchRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No match found with id: " + id));

        if (!passwordEncoder.matches(password, match.getLeaderboard().getPassword())) {
            throw new InvalidLeaderboardPasswordException();
        }

        // Tournament games: removes the bracket result too, or refuses if the
        // winner has already played their next round.
        tournamentService.beforeMatchDelete(match);
        // Its photos, comments and reactions go with it.
        socialService.deleteForMatch(match.getId());
        matchRepository.delete(match);
        return ResponseEntity.noContent().build();
    }
}
