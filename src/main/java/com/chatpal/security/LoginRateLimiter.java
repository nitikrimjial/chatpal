package com.chatpal.security;

import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Slows down password guessing. Failures are counted per username and address together, so a
 * stranger cannot lock the real user out, and per address, to stop one address trying many usernames.
 * Every try counts as a failure until it succeeds, so guesses sent at the same instant cannot slip past.
 */
@Component
public class LoginRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(LoginRateLimiter.class);
    private static final int MAX_PER_USERNAME = 5;
    private static final int MAX_PER_ADDRESS = 20;

    private final RecentCounts failures;

    public LoginRateLimiter(Clock clock) {
        this.failures = new RecentCounts(clock, Duration.ofMinutes(15));
    }

    /** False if this try must be refused. Otherwise check the password, then report how it went. */
    public synchronized boolean tryLogin(String username, String address) {
        if (failures.of(pair(username, address)) >= MAX_PER_USERNAME || failures.of(address) >= MAX_PER_ADDRESS) {
            return false;
        }
        failures.add(pair(username, address));
        failures.add(address);
        return true;
    }

    public synchronized void recordFailure(String username, String address) {
        if (failures.of(pair(username, address)) == MAX_PER_USERNAME || failures.of(address) == MAX_PER_ADDRESS) {
            // The username stays out of the log: people sometimes type their password in that box.
            log.warn("Blocking logins from {} after repeated wrong passwords", address);
        }
    }

    public synchronized void recordSuccess(String username, String address) {
        failures.forget(pair(username, address));
        failures.takeBack(address);
    }

    private static String pair(String username, String address) {
        return address + " " + username;
    }
}
