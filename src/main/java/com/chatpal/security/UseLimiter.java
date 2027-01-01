package com.chatpal.security;

import java.time.Clock;
import java.time.Duration;

/** Allows something a limited number of times within a period, counted separately for each key. */
public class UseLimiter {

    private final RecentCounts uses;
    private final int max;

    public UseLimiter(Clock clock, Duration period, int max) {
        this.uses = new RecentCounts(clock, period);
        this.max = max;
    }

    /** False if the limit is reached. Otherwise this counts as one use. */
    public synchronized boolean tryUse(Object key) {
        String name = String.valueOf(key);
        if (uses.of(name) >= max) {
            return false;
        }
        uses.add(name);
        return true;
    }
}
