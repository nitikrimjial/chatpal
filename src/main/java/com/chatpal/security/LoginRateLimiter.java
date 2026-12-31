package com.chatpal.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Slows down password guessing. Failures are counted per username and address together, so a
 * stranger cannot lock the real user out, and per address, to stop one address trying many usernames.
 * Counts live in memory, which is enough while ChatPal runs as a single server.
 */
@Component
public class LoginRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(LoginRateLimiter.class);
    private static final int MAX_PER_USERNAME = 5;
    private static final int MAX_PER_ADDRESS = 20;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    private final Map<String, Failures> failures = new HashMap<>();
    private final Clock clock;

    public LoginRateLimiter(Clock clock) {
        this.clock = clock;
    }

    public synchronized boolean isBlocked(String username, String address) {
        removeExpired();
        return count(pair(username, address)) >= MAX_PER_USERNAME || count(address) >= MAX_PER_ADDRESS;
    }

    public synchronized void recordFailure(String username, String address) {
        removeExpired();
        add(pair(username, address));
        add(address);
        if (count(pair(username, address)) == MAX_PER_USERNAME || count(address) == MAX_PER_ADDRESS) {
            // The username stays out of the log: people sometimes type their password in that box.
            log.warn("Blocking logins from {} after repeated wrong passwords", address);
        }
    }

    public synchronized void recordSuccess(String username, String address) {
        failures.remove(pair(username, address));
    }

    private int count(String key) {
        Failures found = failures.get(key);
        return found == null ? 0 : found.count();
    }

    private void add(String key) {
        failures.merge(key, new Failures(1, clock.instant()), (old, first) -> new Failures(old.count() + 1, old.since()));
    }

    private void removeExpired() {
        Instant cutoff = clock.instant().minus(WINDOW);
        failures.values().removeIf(f -> f.since().isBefore(cutoff));
    }

    private static String pair(String username, String address) {
        return address + " " + username;
    }

    private record Failures(int count, Instant since) {
    }
}
