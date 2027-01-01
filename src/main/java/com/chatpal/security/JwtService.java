package com.chatpal.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Issues and checks the signed tokens that keep users logged in. */
@Service
public class JwtService {

    public static final Duration LIFETIME = Duration.ofHours(12);
    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey key;
    private final JwtParser parser;
    private final Clock clock;

    public JwtService(@Value("${chatpal.jwt-secret}") String secret, Clock clock) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET must be at least " + MIN_SECRET_BYTES + " characters long");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.clock = clock;
        this.parser = Jwts.parser().verifyWith(key).clock(() -> Date.from(clock.instant())).build();
    }

    public String issue(CurrentUser user, int version) {
        Instant now = clock.instant();
        return Jwts.builder()
                .subject(Long.toString(user.id()))
                .claim("username", user.username())
                .claim("version", version)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(LIFETIME)))
                .signWith(key)
                .compact();
    }

    /** Empty if the token is expired, altered, or not one of ours. */
    public Optional<Login> read(String token) {
        return claims(token).map(claims -> {
            // Tokens from before versions existed have none.
            Integer version = claims.get("version", Integer.class);
            return new Login(new CurrentUser(Long.parseLong(claims.getSubject()), claims.get("username", String.class)),
                    version == null ? 0 : version);
        });
    }

    /** Empty for the same tokens as {@link #read}. */
    public Optional<Instant> expiresAt(String token) {
        return claims(token).map(claims -> claims.getExpiration().toInstant());
    }

    private Optional<Claims> claims(String token) {
        try {
            return Optional.of(parser.parseSignedClaims(token).getPayload());
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
