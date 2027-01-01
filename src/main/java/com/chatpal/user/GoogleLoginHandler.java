package com.chatpal.user;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/** Finds the account of someone who comes back from Google, or lets them create one. */
@Component
class GoogleLoginHandler implements AuthenticationSuccessHandler {

    private final UserService users;
    private final UserRepository accounts;
    private final LoginStarter logins;
    private final GoogleSignUps signUps;

    GoogleLoginHandler(UserService users, UserRepository accounts, LoginStarter logins, GoogleSignUps signUps) {
        this.users = users;
        this.accounts = accounts;
        this.logins = logins;
        this.signUps = signUps;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication answer)
            throws IOException {
        response.sendRedirect(next(GooglePerson.of((OidcUser) answer.getPrincipal()), response));
    }

    private String next(GooglePerson person, HttpServletResponse response) {
        Optional<User> known = accounts.findByGoogleId(person.id());
        if (known.isPresent()) {
            logins.logIn(known.get(), response);
            return "/";
        }
        if (!person.emailChecked()) {
            return "/login?google=failed";
        }
        Optional<User> sameAddress = accounts.findByEmail(person.email());
        if (sameAddress.isEmpty()) {
            signUps.start(person, response);
            return "/register/google";
        }
        if (!person.ownsEmail() || sameAddress.get().getGoogleId() != null) {
            return "/login?google=password";
        }
        logins.logIn(users.connectGoogle(sameAddress.get().getId(), person.id()), response);
        return "/";
    }
}
