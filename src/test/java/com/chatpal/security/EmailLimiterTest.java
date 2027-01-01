package com.chatpal.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class EmailLimiterTest {

    private final MovableClock clock = new MovableClock();
    private final EmailLimiter limiter = new EmailLimiter(clock);

    @Test
    void sendsAtMostFiveEmailsAnHourToOnePerson() {
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryToSend("asha@example.com", "1.1.1." + i)).isTrue();
        }
        assertThat(limiter.tryToSend("asha@example.com", "1.1.1.9")).isFalse();
        assertThat(limiter.tryToSend("ravi@example.com", "1.1.1.9")).isTrue();

        clock.advance(Duration.ofHours(1).plusSeconds(1));
        assertThat(limiter.tryToSend("asha@example.com", "1.1.1.9")).isTrue();
    }

    @Test
    void oneVisitorCannotEmailManyPeople() {
        for (int i = 0; i < 20; i++) {
            assertThat(limiter.tryToSend("person" + i + "@example.com", "6.6.6.6")).isTrue();
        }
        assertThat(limiter.tryToSend("another@example.com", "6.6.6.6")).isFalse();
        assertThat(limiter.tryToSend("another@example.com", "1.1.1.1")).isTrue();
    }
}
