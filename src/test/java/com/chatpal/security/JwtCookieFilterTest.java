package com.chatpal.security;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class JwtCookieFilterTest {

    private static final CurrentUser ASHA = new CurrentUser(7, "asha");

    private final JwtService jwt = new JwtService("a-test-secret-that-is-long-enough-to-use", Clock.systemUTC());
    private final List<Login> checked = new ArrayList<>();
    private final JwtCookieFilter filter = new JwtCookieFilter(new LoginCookie(jwt, new HttpCookies(false)), checked::add);

    @Test
    void checksThatTheLoginWasNotEnded() throws Exception {
        open("/");

        assertThat(checked).containsExactly(new Login(ASHA, 2));
    }

    /** One page loads a dozen of them, and each check asks the database. */
    @ParameterizedTest
    @ValueSource(strings = {"/css/chat.css", "/js/chat/main.js", "/fonts/mukta-400-latin.woff2", "/webjars/x.js", "/favicon.svg"})
    void publicFilesNeedNoCheck(String file) throws Exception {
        open(file);

        assertThat(checked).isEmpty();
    }

    private void open(String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setCookies(new Cookie("chatpal_token", jwt.issue(ASHA, 2)));
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
    }
}
