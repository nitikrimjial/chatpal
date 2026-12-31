package com.chatpal.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Uses a real server, because MockMvc does not run JSP pages. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AccountPagesTest {

    @LocalServerPort
    private int port;
    @Autowired
    private UserRepository users;

    private final HttpClient browser = HttpClient.newBuilder()
            .cookieHandler(new CookieManager()).followRedirects(HttpClient.Redirect.NORMAL).build();

    @AfterEach
    void removeUser() {
        users.findByUsername("pages_test").ifPresent(users::delete);
    }

    @Test
    void registersLogsOutAndLogsInThroughTheRealPages() throws Exception {
        String home = submit("/register", "displayName", "<script>alert(1)</script>", "username", "pages_test", "password", "correct horse");
        assertThat(home).contains("&lt;script&gt;alert(1)&lt;/script&gt;").doesNotContain("<script>alert(1)");

        String loggedOut = submit("/", "/logout");
        assertThat(loggedOut).contains("You're logged out").contains("name=\"password\"");

        String wrong = submit("/login", "username", "pages_test", "password", "nope nope");
        assertThat(wrong).contains("don&#039;t match").contains("value=\"pages_test\"").doesNotContain("nope nope");

        assertThat(submit("/login", "username", "pages_test", "password", "correct horse")).contains("Log out");
    }

    @Test
    void keepsNoSessionOnTheServer() throws Exception {
        HttpResponse<String> login = browser.send(request("/login").build(), HttpResponse.BodyHandlers.ofString());

        assertThat(login.headers().allValues("Set-Cookie")).noneMatch(cookie -> cookie.startsWith("JSESSIONID"));
    }

    @Test
    void pagesCarryTheSecurityHeaders() throws Exception {
        HttpHeaders headers = browser.send(request("/login").build(), HttpResponse.BodyHandlers.discarding()).headers();

        assertThat(headers.firstValue("Content-Security-Policy")).hasValueSatisfying(
                policy -> assertThat(policy).contains("default-src 'self'"));
        assertThat(headers.firstValue("X-Frame-Options")).hasValue("DENY");
        assertThat(headers.firstValue("X-Content-Type-Options")).hasValue("nosniff");
        assertThat(headers.firstValue("Cache-Control")).hasValueSatisfying(
                caching -> assertThat(caching).contains("no-store"));
    }

    @Test
    void unknownAddressesShowChatPalsOwnErrorPage() throws Exception {
        submit("/register", "displayName", "Pages", "username", "pages_test", "password", "correct horse");

        HttpResponse<String> missing = browser.send(request("/nothing-here").build(), HttpResponse.BodyHandlers.ofString());

        assertThat(missing.statusCode()).isEqualTo(404);
        assertThat(missing.body()).contains("This page doesn't exist").doesNotContain("Whitelabel");
    }

    /** Opens a page, then submits its form with the hidden CSRF field found there. */
    private String submit(String page, String... namesAndValues) throws Exception {
        boolean differentTarget = namesAndValues.length % 2 == 1;
        String target = differentTarget ? namesAndValues[0] : page;
        String html = browser.send(request(page).build(), HttpResponse.BodyHandlers.ofString()).body();
        Matcher csrf = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(html);
        assertThat(csrf.find()).as("CSRF field on " + page).isTrue();
        // Browsers load a page's styles before anyone can press its buttons.
        browser.send(request("/css/chatpal.css").build(), HttpResponse.BodyHandlers.discarding());

        StringBuilder body = new StringBuilder("_csrf=" + encode(csrf.group(1)));
        for (int i = differentTarget ? 1 : 0; i < namesAndValues.length; i += 2) {
            body.append('&').append(namesAndValues[i]).append('=').append(encode(namesAndValues[i + 1]));
        }
        return browser.send(request(target).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build(), HttpResponse.BodyHandlers.ofString()).body();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
