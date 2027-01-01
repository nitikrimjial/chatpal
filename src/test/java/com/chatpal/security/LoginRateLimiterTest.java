package com.chatpal.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

class LoginRateLimiterTest {

    private final MovableClock clock = new MovableClock();
    private final LoginRateLimiter limiter = new LoginRateLimiter(clock);

    @Test
    void blocksAfterFiveWrongPasswords() {
        fail("asha", "1.1.1.1", 5);

        assertThat(limiter.tryLogin("asha", "1.1.1.1")).isFalse();
    }

    /** Checking a password takes a moment, so guesses sent together must count before any of them is checked. */
    @Test
    void guessesSentAtTheSameInstantAreCountedToo() {
        long allowed = IntStream.range(0, 100).parallel().filter(i -> limiter.tryLogin("asha", "1.1.1.1")).count();

        assertThat(allowed).isEqualTo(5);
    }

    @Test
    void aStrangerCannotLockTheRealUserOut() {
        fail("asha", "6.6.6.6", 5);

        assertThat(limiter.tryLogin("asha", "1.1.1.1")).isTrue();
    }

    @Test
    void blocksOneAddressTryingManyUsernames() {
        for (int i = 0; i < 20; i++) {
            fail("user" + i, "6.6.6.6", 1);
        }

        assertThat(limiter.tryLogin("someone_new", "6.6.6.6")).isFalse();
    }

    @Test
    void correctPasswordsNeverBlockASharedAddress() {
        for (int i = 0; i < 50; i++) {
            assertThat(limiter.tryLogin("user" + i, "1.1.1.1")).isTrue();
            limiter.recordSuccess("user" + i, "1.1.1.1");
        }
    }

    @Test
    void allowsTryingAgainAfterFifteenMinutes() {
        fail("asha", "1.1.1.1", 5);

        clock.advance(Duration.ofMinutes(15).plusSeconds(1));

        assertThat(limiter.tryLogin("asha", "1.1.1.1")).isTrue();
    }

    @Test
    void aCorrectPasswordClearsEarlierMistakes() {
        fail("asha", "1.1.1.1", 4);
        assertThat(limiter.tryLogin("asha", "1.1.1.1")).isTrue();
        limiter.recordSuccess("asha", "1.1.1.1");

        fail("asha", "1.1.1.1", 4);

        assertThat(limiter.tryLogin("asha", "1.1.1.1")).isTrue();
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void reportsTheBlockedAddressOnceAndNeverTheUsername(CapturedOutput output) {
        fail("maybe-a-password", "203.0.113.9", 5);
        assertThat(limiter.tryLogin("maybe-a-password", "203.0.113.9")).isFalse();

        assertThat(output.getOut()).containsOnlyOnce("203.0.113.9").doesNotContain("maybe-a-password");
    }

    private void fail(String username, String address, int times) {
        for (int i = 0; i < times; i++) {
            assertThat(limiter.tryLogin(username, address)).isTrue();
            limiter.recordFailure(username, address);
        }
    }
}
