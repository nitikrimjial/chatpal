package com.chatpal.security;

import com.chatpal.email.EmailAddress;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/** What a new password must be like. Passwords chosen under earlier rules keep working. */
@Component
public class PasswordRules {

    private static final int MIN_CHARACTERS = 10;
    /** BCrypt ignores everything after this. */
    private static final int MAX_BYTES = 72;
    private static final int SHORTEST_DETAIL = 4;

    private final LeakedPasswords leaked;

    public PasswordRules(LeakedPasswords leaked) {
        this.leaked = leaked;
    }

    /** Says what is wrong with the password, if anything. The details are the account's name, username and email. */
    public Optional<String> problem(String password, String... details) {
        if (password == null || password.codePointCount(0, password.length()) < MIN_CHARACTERS) {
            return Optional.of("Use at least " + MIN_CHARACTERS + " characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return Optional.of("That password is too long. Try a shorter one");
        }
        if (Stream.of(details).anyMatch(detail -> contains(password, detail))) {
            return Optional.of("Don't use your name, username or email in your password");
        }
        if (leaked.isKnown(password)) {
            return Optional.of("This password is known from a data leak. Choose another one");
        }
        return Optional.empty();
    }

    private static boolean contains(String password, String detail) {
        if (detail == null) {
            return false;
        }
        String word = (EmailAddress.isValid(detail) ? EmailAddress.name(detail) : detail).strip().toLowerCase(Locale.ROOT);
        return word.length() >= SHORTEST_DETAIL && password.toLowerCase(Locale.ROOT).contains(word);
    }
}
