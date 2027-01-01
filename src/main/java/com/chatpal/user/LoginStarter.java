package com.chatpal.user;

import com.chatpal.security.CurrentUser;
import com.chatpal.security.LoginCookie;
import com.chatpal.security.LoginRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Checks passwords within the allowed number of guesses, and logs people in. */
@Component
class LoginStarter {

    /** Thrown before the password is even looked at. */
    static class TooManyGuesses extends RuntimeException {
    }

    private final UserService users;
    private final LoginCookie loginCookie;
    private final LoginRateLimiter limiter;

    LoginStarter(UserService users, LoginCookie loginCookie, LoginRateLimiter limiter) {
        this.users = users;
        this.loginCookie = loginCookie;
        this.limiter = limiter;
    }

    /** Empty if the username or email doesn't exist or the password is wrong. */
    Optional<User> check(String usernameOrEmail, String password, HttpServletRequest request) {
        Optional<User> user = users.find(usernameOrEmail);
        // Counted by account, so that switching between username and email gives no extra guesses.
        String name = user.map(User::getUsername).orElseGet(() -> UserService.normalize(usernameOrEmail));
        String address = request.getRemoteAddr();
        if (!limiter.tryLogin(name, address)) {
            throw new TooManyGuesses();
        }
        if (!users.passwordMatches(user, password)) {
            limiter.recordFailure(name, address);
            return Optional.empty();
        }
        limiter.recordSuccess(name, address);
        return user;
    }

    /** Returns where to go next. */
    String logIn(User user, HttpServletResponse response) {
        loginCookie.set(response, new CurrentUser(user.getId(), user.getUsername()), user.getLoginVersion());
        return user.getEmail() == null ? "redirect:/add-email" : "redirect:/";
    }
}
