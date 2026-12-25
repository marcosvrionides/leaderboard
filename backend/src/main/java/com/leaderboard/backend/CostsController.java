package com.leaderboard.backend;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.function.Supplier;

/** Hosting costs for the owner's dashboard. Separate from its statistics, so a problem at Railway can't break those. */
@RestController
public class CostsController {

    private final RailwayCosts costs;
    private final OwnerAccess owner;

    public CostsController(RailwayCosts costs, OwnerAccess owner) {
        this.costs = costs;
        this.owner = owner;
    }

    /** What the project cost in a {@link StatsPeriod}. Responds 204 if no Railway token is set. */
    @GetMapping("/api/admin/costs")
    public ResponseEntity<RailwayCosts.PeriodCosts> period(
            @RequestHeader(value = "X-Admin-Password", required = false) String password,
            @RequestParam(defaultValue = "past-month") String period,
            @RequestParam(defaultValue = "UTC") String timeZone) {
        owner.require(password);
        StatsPeriod chosen = StatsPeriod.require(period);
        return respond(() -> costs.during(chosen, StatsPeriod.zone(timeZone)));
    }

    /** What the project costs this billing month. Responds 204 if no Railway token is set. */
    @GetMapping("/api/admin/costs/billing-month")
    public ResponseEntity<RailwayCosts.BillingMonth> billingMonth(
            @RequestHeader(value = "X-Admin-Password", required = false) String password) {
        owner.require(password);
        return respond(costs::billingMonth);
    }

    private <T> ResponseEntity<T> respond(Supplier<T> answer) {
        return costs.isSetUp()
                ? ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(answer.get())
                : ResponseEntity.noContent().build();
    }
}
