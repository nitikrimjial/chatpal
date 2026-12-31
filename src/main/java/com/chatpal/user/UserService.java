package com.chatpal.user;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    static final String USERNAME = "[a-z0-9_]{3,30}";
    private static final int MAX_SEARCH_RESULTS = 20;

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final String hashForUnknownUsers;

    public UserService(UserRepository users, PasswordEncoder passwords) {
        this.users = users;
        this.passwords = passwords;
        this.hashForUnknownUsers = passwords.encode("no user has this password");
    }

    public User register(RegisterForm form) {
        if (users.findByUsername(form.username()).isPresent()) {
            throw new UsernameTakenException();
        }
        try {
            return users.saveAndFlush(new User(form.username(), form.displayName(), passwords.encode(form.password())));
        } catch (DataIntegrityViolationException e) {
            // Someone else took the name between the check and the save.
            throw new UsernameTakenException();
        }
    }

    /** Empty if the username or password is wrong. */
    public Optional<User> authenticate(String username, String password) {
        Optional<User> user = users.findByUsername(username);
        // Unknown usernames do the same slow check, so response time does not reveal who has an account.
        boolean matches = passwords.matches(password, user.map(User::getPasswordHash).orElse(hashForUnknownUsers));
        return matches ? user : Optional.empty();
    }

    /** People whose username starts with the given text, leaving out the person searching. */
    public List<UserView> search(String text, long searcherId) {
        String start = normalize(text);
        if (start.isEmpty()) {
            return List.of();
        }
        return users.findByUsernameStartingWithAndIdNotOrderByUsername(start, searcherId, Limit.of(MAX_SEARCH_RESULTS))
                .stream().map(UserView::of).toList();
    }

    @Transactional
    public void recordLastSeen(long userId, Instant at) {
        users.findById(userId).ifPresent(user -> user.setLastSeenAt(at));
    }

    /**
     * The username to log in with, or "" if nobody can have it. The database ignores accents, so other spellings of a
     * name would find its account and get their own set of guesses.
     */
    public static String loginName(String typed) {
        String name = normalize(typed);
        return name.matches(USERNAME) ? name : "";
    }

    /** The form a username is stored in, whatever was typed. */
    public static String normalize(String username) {
        return username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
    }
}
