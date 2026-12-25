package com.leaderboard.backend;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** Hosting costs for the owner's dashboard. Separate from its statistics, so a problem at Railway can't break those. */
@RestController
public class CostsController {

    private final RailwayCosts costs;
    private final OwnerAccess owner;

    public CostsController(RailwayCosts costs, OwnerAccess owner) {
        this.costs = costs;
        this.owner = owner;
    }

    /** Responds 204 if no Railway token is set. */
    @GetMapping("/api/admin/costs")
    public ResponseEntity<RailwayCosts.Costs> costs(
            @RequestHeader(value = "X-Admin-Password", required = false) String password) {
        owner.require(password);
        return costs.get()
                .map(c -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(c))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
