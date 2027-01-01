package com.chatpal.user;

import com.chatpal.contact.BlockService;
import com.chatpal.email.EmailAddress;
import com.chatpal.security.ActiveLogins;
import com.chatpal.security.Login;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService implements ActiveLogins {

    static final String USERNAME = "[a-z0-9_]{3,30}";
    static final String USERNAME_HELP = "Use 3 to 30 letters, numbers or underscores";
    private static final int MAX_SEARCH_RESULTS = 20;

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final BlockService blocks;
    private final String hashForUnknownUsers;

    public UserService(UserRepository users, PasswordEncoder passwords, BlockService blocks) {
        this.users = users;
        this.passwords = passwords;
        this.blocks = blocks;
        this.hashForUnknownUsers = passwords.encode("no user has this password");
    }

    public boolean isTaken(String username) {
        return users.findByUsername(username).isPresent();
    }

    public String hash(String password) {
        return passwords.encode(password);
    }

    /** Creates the account that was waiting for its email to be confirmed. */
    public User register(EmailCode confirmed) {
        if (isTaken(confirmed.getUsername())) {
            throw new UsernameTakenException();
        }
        User user = new User(confirmed.getUsername(), confirmed.getDisplayName(), confirmed.getPasswordHash());
        user.setEmail(confirmed.getEmail());
        return create(user);
    }

    /** Creates an account without a password. Google already confirmed the address. */
    User registerWithGoogle(GooglePerson person, String username, String displayName) {
        if (isTaken(username)) {
            throw new UsernameTakenException();
        }
        User user = new User(username, displayName, null);
        user.setEmail(person.email());
        user.setGoogleId(person.id());
        return create(user);
    }

    /** From now on, the person can also log in with Google. */
    @Transactional
    public User connectGoogle(long userId, String googleId) {
        User user = users.findById(userId).orElseThrow();
        user.setGoogleId(googleId);
        return user;
    }

    private User create(User user) {
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Someone else took the username or confirmed the address between the check and the save.
            if (users.findByEmail(user.getEmail()).isPresent()) {
                throw EmailCodeService.wrongCode();
            }
            throw new UsernameTakenException();
        }
    }

    /** Adds a confirmed address to an account that has none. */
    public void addEmail(long userId, String email) {
        User user = users.findById(userId).orElseThrow();
        if (user.getEmail() != null) {
            return;
        }
        user.setEmail(email);
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw EmailCodeService.wrongCode();
        }
    }

    /** Sets the password and ends all earlier logins. Empty if no account has this address. */
    @Transactional
    public Optional<User> changePassword(String email, String newPassword) {
        Optional<User> user = users.findByEmail(email);
        user.ifPresent(found -> found.changePassword(passwords.encode(newPassword)));
        return user;
    }

    @Override
    public boolean isActive(Login login) {
        return users.findLoginVersion(login.user().id()).filter(version -> version == login.version()).isPresent();
    }

    public Optional<User> find(String usernameOrEmail) {
        String email = EmailAddress.normalize(usernameOrEmail);
        return EmailAddress.isValid(email) ? users.findByEmail(email)
                : Optional.of(loginName(usernameOrEmail)).filter(name -> !name.isEmpty()).flatMap(users::findByUsername);
    }

    /** Without an account or a password, does the same slow check, so response time does not reveal it. */
    public boolean passwordMatches(Optional<User> user, String password) {
        Optional<String> hash = user.map(User::getPasswordHash);
        return passwords.matches(password, hash.orElse(hashForUnknownUsers)) && hash.isPresent();
    }

    /** People whose username starts with the given text, leaving out the person searching and anyone a block keeps apart from them. */
    public List<UserView> search(String text, long searcherId) {
        String start = normalize(text);
        if (start.isEmpty()) {
            return List.of();
        }
        Set<Long> leftOut = new HashSet<>(blocks.hiddenFrom(searcherId));
        leftOut.add(searcherId);
        return users.findByUsernameStartingWithAndIdNotInOrderByUsername(start, leftOut, Limit.of(MAX_SEARCH_RESULTS))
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
    private static String loginName(String typed) {
        String name = normalize(typed);
        return name.matches(USERNAME) ? name : "";
    }

    /** The form a username is stored in, whatever was typed. */
    public static String normalize(String username) {
        return username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
    }
}
