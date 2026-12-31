package com.chatpal.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

/** Keeps the login token in a cookie that page scripts cannot read. */
@Component
public class LoginCookie {

    private static final String NAME = "chatpal_token";

    private final JwtService jwt;
    private final boolean secure;

    public LoginCookie(JwtService jwt, @Value("${chatpal.secure-cookies}") boolean secure) {
        this.jwt = jwt;
        this.secure = secure;
    }

    public void set(HttpServletResponse response, CurrentUser user) {
        write(response, jwt.issue(user), JwtService.LIFETIME);
    }

    public void clear(HttpServletResponse response) {
        write(response, "", Duration.ZERO);
    }

    public Optional<CurrentUser> read(HttpServletRequest request) {
        return token(request).flatMap(jwt::read);
    }

    Optional<String> token(HttpServletRequest request) {
        return Optional.ofNullable(WebUtils.getCookie(request, NAME)).map(Cookie::getValue);
    }

    private void write(HttpServletResponse response, String value, Duration maxAge) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(NAME, value)
                .httpOnly(true).secure(secure).sameSite("Lax").path("/").maxAge(maxAge).build().toString());
    }
}
