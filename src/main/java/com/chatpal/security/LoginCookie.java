package com.chatpal.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Keeps the login token in a cookie. */
@Component
public class LoginCookie {

    private static final String NAME = "chatpal_token";

    private final JwtService jwt;
    private final HttpCookies cookies;

    public LoginCookie(JwtService jwt, HttpCookies cookies) {
        this.jwt = jwt;
        this.cookies = cookies;
    }

    public void set(HttpServletResponse response, CurrentUser user, int version) {
        cookies.set(response, NAME, jwt.issue(user, version), JwtService.LIFETIME);
    }

    public void clear(HttpServletResponse response) {
        cookies.clear(response, NAME);
    }

    public Optional<Login> read(HttpServletRequest request) {
        return token(request).flatMap(jwt::read);
    }

    Optional<String> token(HttpServletRequest request) {
        return cookies.read(request, NAME);
    }
}
