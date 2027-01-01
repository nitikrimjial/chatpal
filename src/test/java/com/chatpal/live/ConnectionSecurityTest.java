package com.chatpal.live;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chatpal.security.CurrentUser;
import com.chatpal.security.JwtService;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.web.socket.WebSocketHttpHeaders;

class ConnectionSecurityTest extends LiveTest {

    @Autowired
    private JwtService tokens;
    @Value("${chatpal.jwt-secret}")
    private String secret;

    @Test
    void visitorsCannotConnect() {
        assertThatThrownBy(() -> ChatClient.connect(port, new WebSocketHttpHeaders())).hasStackTraceContaining("[401]");
    }

    @Test
    void otherWebsitesCannotConnectAsTheUser() throws Exception {
        assertThatThrownBy(() -> ChatClient.connect(port, headersFrom("https://evil.example"))).hasStackTraceContaining("[403]");

        ChatClient.connect(port, headersFrom("http://localhost:" + port)).disconnect();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/queue/**", "/queue/events", "/topic/**", "/user/live_asha/queue/events", "/**"})
    void nobodyCanListenToOtherPeoplesEvents(String destination) throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient meeras = open(meera);

        meeras.subscribe(destination);
        meeras.soon();
        ashas.sendMessage(trip, "Private", "1");
        ashas.next("MESSAGE");

        assertThat(meeras.soon()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/user/live_asha/queue/events", "/queue/events", "/topic/events"})
    void nobodyCanSendFakeEvents(String destination) throws Exception {
        ChatClient ashas = open(asha);
        ChatClient meeras = open(meera);

        meeras.send(destination, "{\"type\": \"MESSAGE\", \"data\": {}}");

        assertThat(ashas.soon()).isEmpty();
    }

    @Test
    void loggingOutEndsTheConnectionsThatAreStillOpen() throws Exception {
        String login = tokens.issue(new CurrentUser(asha.getId(), asha.getUsername()), 0);
        ChatClient tab = ChatClient.open(port, login);
        TimeUnit.SECONDS.sleep(1); // Logins within the same second are identical.
        ChatClient otherDevice = open(asha);

        assertThat(logOut(login)).isEqualTo(302);

        assertThat(tab.isClosedByServer()).isTrue();
        assertThat(otherDevice.isOpen()).isTrue();
    }

    @Test
    void aConnectionEndsWhenItsLoginRunsOut() throws Exception {
        Clock almostTwelveHoursAgo = Clock.offset(Clock.systemUTC(), JwtService.LIFETIME.negated().plusSeconds(3));
        String token = new JwtService(secret, almostTwelveHoursAgo).issue(new CurrentUser(asha.getId(), asha.getUsername()), 0);
        ChatClient ashas = ChatClient.open(port, token);

        assertThat(ashas.isOpen()).isTrue();
        assertThat(ashas.isClosedByServer()).isTrue();
    }

    @Test
    void aFloodOfMessagesEndsTheConnection() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);

        try {
            for (int i = 0; i < 1000; i++) {
                ashas.send("/app/typing", "{\"conversationId\": " + trip + "}");
            }
        } catch (RuntimeException e) {
            // The connection ended before everything was sent.
        }

        assertThat(ashas.isClosedByServer()).isTrue();
    }

    @Test
    void onePersonCannotOpenAnEndlessNumberOfConnections() throws Exception {
        List<StompSession> opened = new ArrayList<>();
        try {
            for (int i = 0; i < 20; i++) {
                opened.add(ChatClient.connect(port, headersFrom("http://localhost:" + port)));
            }
            assertThatThrownBy(() -> opened.add(ChatClient.connect(port, headersFrom("http://localhost:" + port))));
            assertThat(opened).hasSize(20).allMatch(StompSession::isConnected);
        } finally {
            opened.stream().filter(StompSession::isConnected).forEach(StompSession::disconnect);
        }
    }

    private int logOut(String login) throws Exception {
        HttpClient browser = HttpClient.newHttpClient();
        HttpRequest.Builder loginPage = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/login"));
        HttpResponse<String> page = browser.send(loginPage.build(), HttpResponse.BodyHandlers.ofString());
        Matcher csrf = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(page.body());
        assertThat(csrf.find()).isTrue();
        String csrfCookie = page.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
        return browser.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/logout"))
                .header("Cookie", csrfCookie + "; chatpal_token=" + login)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("_csrf=" + URLEncoder.encode(csrf.group(1), StandardCharsets.UTF_8)))
                .build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private WebSocketHttpHeaders headersFrom(String origin) {
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.setOrigin(origin);
        headers.add("Cookie", "chatpal_token=" + tokens.issue(new CurrentUser(asha.getId(), asha.getUsername()), 0));
        return headers;
    }
}
