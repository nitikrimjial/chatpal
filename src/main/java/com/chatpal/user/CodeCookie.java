package com.chatpal.user;

import com.chatpal.security.HttpCookies;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Remembers which code this browser asked for. */
@Component
class CodeCookie {

    private static final String NAME = "chatpal_code";

    private final EmailCodeService codes;
    private final HttpCookies cookies;

    CodeCookie(EmailCodeService codes, HttpCookies cookies) {
        this.codes = codes;
        this.cookies = cookies;
    }

    void set(HttpServletResponse response, String id) {
        cookies.set(response, NAME, id, EmailCodeService.REQUEST_LIFETIME);
    }

    void clear(HttpServletResponse response) {
        cookies.clear(response, NAME);
    }

    Optional<EmailCode> read(HttpServletRequest request) {
        return cookies.read(request, NAME).flatMap(codes::find);
    }
}
