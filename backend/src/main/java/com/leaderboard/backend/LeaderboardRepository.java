package com.leaderboard.backend;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LeaderboardRepository extends JpaRepository<Leaderboard, String> {

    Optional<Leaderboard> findByStripeSubscriptionId(String stripeSubscriptionId);
}
