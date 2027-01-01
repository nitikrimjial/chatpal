package com.chatpal.user;

import com.chatpal.security.HttpCookies;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * People who came from Google for the first time and still have to choose a username. Kept in memory: if the server
 * restarts, they press the Google button again.
 */
@Component
class GoogleSignUps {

    private static final String COOKIE = "chatpal_google_signup";
    private static final Duration LIFETIME = Duration.ofMinutes(30);
    private static final int MAX_WAITING = 1000;

    private final Map<String, Waiting> waiting = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Waiting> eldest) {
            return size() > MAX_WAITING;
        }
    };
    private final SecureRandom random = new SecureRandom();
    private final HttpCookies cookies;
    private final Clock clock;

    GoogleSignUps(HttpCookies cookies, Clock clock) {
        this.cookies = cookies;
        this.clock = clock;
    }

    void start(GooglePerson person, HttpServletResponse response) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String id = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        synchronized (waiting) {
            waiting.put(id, new Waiting(person, clock.instant().plus(LIFETIME)));
        }
        cookies.set(response, COOKIE, id, LIFETIME);
    }

    Optional<GooglePerson> find(HttpServletRequest request) {
        synchronized (waiting) {
            waiting.values().removeIf(entry -> entry.until().isBefore(clock.instant()));
            return cookies.read(request, COOKIE).map(waiting::get).map(Waiting::person);
        }
    }

    void finish(HttpServletRequest request, HttpServletResponse response) {
        synchronized (waiting) {
            cookies.read(request, COOKIE).ifPresent(waiting::remove);
        }
        cookies.clear(response, COOKIE);
    }

    private record Waiting(GooglePerson person, Instant until) {
    }
}
