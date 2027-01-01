package com.chatpal;

import static org.assertj.core.api.Assertions.assertThat;

import com.chatpal.security.CurrentUser;
import com.chatpal.security.JwtService;
import com.chatpal.user.User;
import com.chatpal.user.UserRepository;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/** The live site sits behind a proxy that handles HTTPS and passes on the visitor's address. */
@ActiveProfiles("prod")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        // The local test database has no certificate that could be verified.
        properties = {"spring.datasource.hikari.data-source-properties.sslMode=PREFERRED",
                "BREVO_API_KEY=never-used", "MAIL_FROM=chatpal@example.com",
                "CHATPAL_GOOGLE_CLIENT_ID=live-client", "CHATPAL_GOOGLE_CLIENT_SECRET=never-used"})
class ProductionProfileTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtService tokens;
    @Autowired
    private UserRepository users;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void sendsCookiesOnlyOverHttps() throws Exception {
        HttpResponse<String> login = get("/login");

        assertThat(login.headers().allValues("Set-Cookie")).isNotEmpty().allMatch(cookie -> cookie.contains("; Secure"));
    }

    @Test
    void tellsBrowsersToStayOnHttps() throws Exception {
        assertThat(get("/login").headers().firstValue("Strict-Transport-Security")).isPresent();
        assertThat(get("/").headers().firstValue("Location")).hasValue("/login");
    }

    @Test
    void sendsPeopleToGoogleAndBackOverHttps() throws Exception {
        assertThat(get("/login").body()).contains("Continue with Google");

        HttpResponse<String> start = get("/oauth2/authorization/google");

        assertThat(start.headers().firstValue("Location").orElseThrow()).startsWith("https://accounts.google.com/")
                .contains("client_id=live-client").contains("redirect_uri=https://localhost");
        assertThat(start.headers().allValues("Set-Cookie")).isNotEmpty().allMatch(cookie -> cookie.contains("; Secure"));
    }

    @Test
    void thePrivacyPageSaysWhereToWrite() throws Exception {
        assertThat(get("/privacy").body()).contains("href=\"mailto:chatpal@example.com\"");
    }

    /** Otherwise a browser could run a new script together with an old one after an update. */
    @Test
    void browsersAskWhetherScriptsHaveChanged() throws Exception {
        HttpResponse<String> script = get("/js/chat/main.js");
        assertThat(script.headers().firstValue("Cache-Control")).hasValue("no-cache");

        String changed = script.headers().firstValue("Last-Modified").orElseThrow();
        assertThat(client.send(proxied("/js/chat/main.js").header("If-Modified-Since", changed).build(),
                HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(304);
    }

    @Test
    void refusesHugeForms() throws Exception {
        assertThat(logIn("x".repeat(50_000), "203.0.113.9", "192.0.2.1")).isEqualTo(413);
    }

    @Test
    void oneVisitorsWrongPasswordsDoNotLockOutEveryone() throws Exception {
        for (int i = 0; i < 20; i++) {
            assertThat(logIn("nobody_" + i, "203.0.113.7", "198.51.100." + i)).isEqualTo(401);
        }

        assertThat(logIn("nobody_x", "203.0.113.7", "192.0.2.1")).as("same visitor, faked forwarding header").isEqualTo(429);
        assertThat(logIn("nobody_x", "203.0.113.8", "192.0.2.1")).as("another visitor").isEqualTo(401);
    }

    /** Checked with a plain request: anything but a refusal means the server accepts where the connection comes from. */
    @Test
    void liveConnectionsAreOnlyAcceptedFromTheSiteItself() throws Exception {
        User visitor = users.save(new User("proxy_test", "Visitor", "hash"));
        try {
            assertThat(openLiveConnection(visitor, "https://localhost")).isNotIn(401, 403);
            assertThat(openLiveConnection(visitor, "https://evil.example")).isEqualTo(403);
        } finally {
            users.delete(visitor);
        }
    }

    private int openLiveConnection(User visitor, String origin) throws Exception {
        String token = tokens.issue(new CurrentUser(visitor.getId(), visitor.getUsername()), 0);
        return client.send(proxied("/ws").header("Cookie", "chatpal_token=" + token).header("Origin", origin).build(),
                HttpResponse.BodyHandlers.ofString()).statusCode();
    }

    private int logIn(String username, String visitor, String fakeForwardedFor) throws Exception {
        HttpResponse<String> page = get("/login");
        Matcher csrf = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(page.body());
        assertThat(csrf.find()).isTrue();
        String cookies = page.headers().allValues("Set-Cookie").stream()
                .map(cookie -> cookie.substring(0, cookie.indexOf(';'))).collect(Collectors.joining("; "));
        String form = "username=" + username + "&password=wrong&_csrf=" + URLEncoder.encode(csrf.group(1), StandardCharsets.UTF_8);
        return client.send(proxied("/login").header("Cookie", cookies)
                .header("CF-Connecting-IP", visitor).header("X-Forwarded-For", fakeForwardedFor)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build(), HttpResponse.BodyHandlers.ofString()).statusCode();
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(proxied(path).header("CF-Connecting-IP", "203.0.113.1").build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder proxied(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).header("X-Forwarded-Proto", "https");
    }
}
