package com.chatpal.user;

import com.chatpal.email.MailNotSentException;
import com.chatpal.security.EmailLimiter;
import com.chatpal.user.EmailCode.Purpose;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Sends 6-digit codes by email and checks them. A code is short, so it only lasts 10 minutes, allows 5 tries and works
 * in no other browser than the one that asked for it.
 */
@Service
public class EmailCodeService {

    private static final Logger log = LoggerFactory.getLogger(EmailCodeService.class);
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    private static final Duration WAIT_BEFORE_RESENDING = Duration.ofMinutes(1);
    private static final int MAX_TRIES = 5;
    /** How long someone can keep asking for new codes before starting over. */
    static final Duration REQUEST_LIFETIME = Duration.ofHours(1);

    private final EmailCodeRepository codes;
    private final UserRepository users;
    private final AccountEmails emails;
    private final EmailLimiter limiter;
    private final Clock clock;
    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public EmailCodeService(EmailCodeRepository codes, UserRepository users, AccountEmails emails, EmailLimiter limiter,
            Clock clock, @Value("${chatpal.jwt-secret}") String secret) {
        this.codes = codes;
        this.users = users;
        this.emails = emails;
        this.limiter = limiter;
        this.clock = clock;
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    /** Sends the first code. Returns the id that the browser needs to use it. */
    public String start(EmailCode request, String visitorAddress) {
        allowSending(request, visitorAddress);
        codes.removeOlderThan(now().minus(REQUEST_LIFETIME));
        byte[] id = new byte[32];
        random.nextBytes(id);
        request.start(Base64.getUrlEncoder().withoutPadding().encodeToString(id), now());
        try {
            sendNewCode(request);
        } catch (EmailCodeException e) {
            codes.remove(request.getId());
            throw e;
        }
        return request.getId();
    }

    /** What this browser is waiting for a code for, if anything. */
    public Optional<EmailCode> find(String id) {
        return Optional.ofNullable(id).flatMap(codes::findById)
                .filter(request -> request.getCreatedAt().plus(REQUEST_LIFETIME).isAfter(now()));
    }

    public void resend(EmailCode request, String visitorAddress) {
        if (secondsUntilResend(request) > 0) {
            throw new EmailCodeException(HttpStatus.TOO_MANY_REQUESTS, "Wait a minute before asking for another code.");
        }
        allowSending(request, visitorAddress);
        sendNewCode(request);
    }

    public long secondsUntilResend(EmailCode request) {
        return Math.max(0, Duration.between(now(), request.getSentAt().plus(WAIT_BEFORE_RESENDING)).toSeconds());
    }

    /** Uses up the code if it is right, and otherwise says what is wrong. */
    public void use(EmailCode request, String typed) {
        if (request.getSentAt().plus(CODE_LIFETIME).isBefore(now())) {
            throw new EmailCodeException(HttpStatus.UNPROCESSABLE_CONTENT, "That code has expired. Send a new one.");
        }
        String code = typed.replaceAll("[\\s-]", "");
        if (!code.matches("[0-9]{6}")) {
            throw wrongCode();
        }
        if (codes.countTry(request.getId(), MAX_TRIES) == 0) {
            throw new EmailCodeException(HttpStatus.TOO_MANY_REQUESTS, "Too many wrong codes. Send a new one.");
        }
        // Read again, because a new code may have been sent a moment ago.
        String expected = codes.findById(request.getId()).map(EmailCode::getCodeHash).orElse("");
        boolean right = MessageDigest.isEqual(hash(request.getId(), code).getBytes(StandardCharsets.US_ASCII),
                expected.getBytes(StandardCharsets.US_ASCII));
        if (!right || codes.remove(request.getId()) == 0) {
            throw wrongCode();
        }
    }

    static EmailCodeException wrongCode() {
        return new EmailCodeException(HttpStatus.UNPROCESSABLE_CONTENT, "That code isn't right. Check the newest email and try again.");
    }

    private void allowSending(EmailCode request, String visitorAddress) {
        if (!limiter.tryToSend(request.getEmail(), visitorAddress)) {
            throw new EmailCodeException(HttpStatus.TOO_MANY_REQUESTS, "Too many codes were requested. Try again in an hour.");
        }
    }

    private void sendNewCode(EmailCode request) {
        String code = "%06d".formatted(random.nextInt(1_000_000));
        request.renew(hash(request.getId(), code), now());
        codes.saveAndFlush(request);
        Optional<User> owner = users.findByEmail(request.getEmail());
        if (request.getPurpose() == Purpose.RESET) {
            // Sent in the background and without reporting problems: both would reveal that the account exists.
            owner.ifPresent(user -> inBackground(() -> emails.sendResetCode(user, code)));
            return;
        }
        try {
            if (owner.isPresent()) {
                emails.sendAlreadyRegistered(owner.get());
            } else {
                emails.sendConfirmationCode(request.getEmail(), code);
            }
        } catch (MailNotSentException e) {
            log.error("A code could not be sent", e);
            throw new EmailCodeException(HttpStatus.SERVICE_UNAVAILABLE,
                    "We couldn't send the email. Check the address, or try again in a few minutes.");
        }
    }

    static void inBackground(Runnable sending) {
        Thread.ofVirtual().start(() -> {
            try {
                sending.run();
            } catch (MailNotSentException e) {
                log.error("An email could not be sent", e);
            }
        });
    }

    /** Six digits are quickly guessed from a plain hash, so this one also needs the server's secret. */
    private String hash(String id, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            byte[] hash = mac.doFinal(("email-code:" + id + ":" + code).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
