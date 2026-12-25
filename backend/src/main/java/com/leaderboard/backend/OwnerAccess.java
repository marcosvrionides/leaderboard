package com.leaderboard.backend;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/** Lets only the site's owner in, by the password in {@code app.admin.password}. */
@Component
public class OwnerAccess {

    private static final Logger log = LoggerFactory.getLogger(OwnerAccess.class);

    /** Long enough that guessing over the network is hopeless. */
    static final int MIN_PASSWORD_LENGTH = 12;

    private final String password;

    public OwnerAccess(@Value("${app.admin.password:}") String password) {
        this.password = password;
        if (!isSetUp()) {
            log.warn("The usage dashboard is off: set app.admin.password (APP_ADMIN_PASSWORD) to at least {} plain (ASCII) characters.",
                    MIN_PASSWORD_LENGTH);
        }
    }

    /**
     * Accented letters are refused because servers without a locale set (most
     * containers) garble them in environment variables, so no login would work.
     */
    private boolean isSetUp() {
        return password.length() >= MIN_PASSWORD_LENGTH && password.chars().allMatch(c -> c >= ' ' && c <= '~');
    }

    /** @param given the X-Admin-Password header: Base64 of the password's UTF-8 bytes, as headers only carry Latin-1 */
    void require(String given) {
        if (!isSetUp()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The dashboard isn't set up yet. Set APP_ADMIN_PASSWORD (at least " + MIN_PASSWORD_LENGTH
                            + " unaccented letters, numbers or symbols) on the server and restart it.");
        }
        byte[] expected = Base64.getEncoder().encode(password.getBytes(StandardCharsets.UTF_8));
        if (given == null || !MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8), expected)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "That's not the dashboard password.");
        }
    }
}
