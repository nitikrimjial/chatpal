package com.chatpal.user;

import java.util.Locale;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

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

    /** The form a username is stored in, whatever was typed. */
    public static String normalize(String username) {
        return username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
    }
}
