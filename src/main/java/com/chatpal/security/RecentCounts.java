package com.chatpal.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Counts how often something happened lately. Counts live in memory, which is enough while ChatPal runs as a single
 * server. Not safe for simultaneous use: the limiters that own it do the locking.
 */
class RecentCounts {

    private final Map<String, Count> counts = new HashMap<>();
    private final Clock clock;
    private final Duration window;

    RecentCounts(Clock clock, Duration window) {
        this.clock = clock;
        this.window = window;
    }

    int of(String key) {
        Instant cutoff = clock.instant().minus(window);
        counts.values().removeIf(count -> count.since().isBefore(cutoff));
        Count found = counts.get(key);
        return found == null ? 0 : found.number();
    }

    void add(String key) {
        counts.merge(key, new Count(1, clock.instant()), (old, first) -> new Count(old.number() + 1, old.since()));
    }

    void takeBack(String key) {
        counts.computeIfPresent(key, (same, old) -> old.number() == 1 ? null : new Count(old.number() - 1, old.since()));
    }

    void forget(String key) {
        counts.remove(key);
    }

    private record Count(int number, Instant since) {
    }
}
