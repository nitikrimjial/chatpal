package com.chatpal.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Date;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "a-test-secret-that-is-long-enough-to-use";
    private static final CurrentUser ASHA = new CurrentUser(7, "asha");

    private final MovableClock clock = new MovableClock();
    private final JwtService jwt = new JwtService(SECRET, clock);

    @Test
    void aTokenIdentifiesTheUserItWasIssuedTo() {
        assertThat(jwt.read(jwt.issue(ASHA, 3))).contains(new Login(ASHA, 3));
    }

    /** They were issued before tokens carried a version, and should survive the update. */
    @Test
    void tokensWithoutAVersionCountAsTheFirst() {
        String old = Jwts.builder().subject("7").claim("username", "asha").expiration(Date.from(clock.instant().plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();

        assertThat(jwt.read(old)).contains(new Login(ASHA, 0));
    }

    @Test
    void aTokenStopsWorkingAfterTwelveHours() {
        String token = jwt.issue(ASHA, 3);

        clock.advance(Duration.ofHours(12).minusSeconds(1));
        assertThat(jwt.read(token)).contains(new Login(ASHA, 3));

        clock.advance(Duration.ofSeconds(2));
        assertThat(jwt.read(token)).isEmpty();
    }

    @Test
    void rejectsATokenChangedToNameAnotherUser() {
        String[] parts = jwt.issue(ASHA, 3).split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        String forged = payload.replace("asha", "ravi");
        assertThat(forged).isNotEqualTo(payload);
        parts[1] = Base64.getUrlEncoder().withoutPadding().encodeToString(forged.getBytes(StandardCharsets.UTF_8));

        assertThat(jwt.read(String.join(".", parts))).isEmpty();
    }

    @Test
    void rejectsATokenSignedWithAnotherSecret() {
        JwtService attacker = new JwtService("another-secret-that-is-also-long-enough", clock);

        assertThat(jwt.read(attacker.issue(ASHA, 3))).isEmpty();
    }

    @Test
    void rejectsAnUnsignedToken() {
        String[] parts = jwt.issue(ASHA, 3).split("\\.");
        String header = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));

        assertThat(jwt.read(header + "." + parts[1] + ".")).isEmpty();
    }

    @Test
    void rejectsTextThatIsNotAToken() {
        assertThat(jwt.read("")).isEmpty();
        assertThat(jwt.read("hello")).isEmpty();
    }

    @Test
    void refusesToStartWithAWeakSecret() {
        assertThatThrownBy(() -> new JwtService("too-short", clock))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }
}
