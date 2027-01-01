package com.chatpal.security;

import java.time.Clock;
import java.time.Duration;
import org.springframework.stereotype.Component;

/** Keeps ChatPal from flooding anyone's inbox, and one visitor from using up the emails that can be sent in a day. */
@Component
public class EmailLimiter {

    private static final int MAX_PER_RECIPIENT = 5;
    private static final int MAX_PER_VISITOR = 20;

    private final RecentCounts sent;

    public EmailLimiter(Clock clock) {
        this.sent = new RecentCounts(clock, Duration.ofHours(1));
    }

    /** False if the email must not be sent. Otherwise it counts as sent. */
    public synchronized boolean tryToSend(String recipient, String visitorAddress) {
        if (sent.of(recipient) >= MAX_PER_RECIPIENT || sent.of(visitorAddress) >= MAX_PER_VISITOR) {
            return false;
        }
        sent.add(recipient);
        sent.add(visitorAddress);
        return true;
    }
}
