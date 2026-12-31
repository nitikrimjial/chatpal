package com.chatpal.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class LoginRateLimiterTest {

    private final MovableClock clock = new MovableClock();
    private final LoginRateLimiter limiter = new LoginRateLimiter(clock);

    @Test
    void blocksAfterFiveWrongPasswords() {
        fail("asha", "1.1.1.1", 4);
        assertThat(limiter.isBlocked("asha", "1.1.1.1")).isFalse();

        fail("asha", "1.1.1.1", 1);
        assertThat(limiter.isBlocked("asha", "1.1.1.1")).isTrue();
    }

    @Test
    void aStrangerCannotLockTheRealUserOut() {
        fail("asha", "6.6.6.6", 5);

        assertThat(limiter.isBlocked("asha", "1.1.1.1")).isFalse();
    }

    @Test
    void blocksOneAddressTryingManyUsernames() {
        for (int i = 0; i < 20; i++) {
            limiter.recordFailure("user" + i, "6.6.6.6");
        }

        assertThat(limiter.isBlocked("someone_new", "6.6.6.6")).isTrue();
    }

    @Test
    void allowsTryingAgainAfterFifteenMinutes() {
        fail("asha", "1.1.1.1", 5);

        clock.advance(Duration.ofMinutes(15).plusSeconds(1));

        assertThat(limiter.isBlocked("asha", "1.1.1.1")).isFalse();
    }

    @Test
    void aCorrectPasswordClearsEarlierMistakes() {
        fail("asha", "1.1.1.1", 4);
        limiter.recordSuccess("asha", "1.1.1.1");

        fail("asha", "1.1.1.1", 4);

        assertThat(limiter.isBlocked("asha", "1.1.1.1")).isFalse();
    }

    private void fail(String username, String address, int times) {
        for (int i = 0; i < times; i++) {
            limiter.recordFailure(username, address);
        }
    }
}
