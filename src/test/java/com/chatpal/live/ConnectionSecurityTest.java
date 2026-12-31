package com.chatpal.live;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chatpal.security.CurrentUser;
import com.chatpal.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.socket.WebSocketHttpHeaders;

class ConnectionSecurityTest extends LiveTest {

    @Autowired
    private JwtService tokens;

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

    private WebSocketHttpHeaders headersFrom(String origin) {
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.setOrigin(origin);
        headers.add("Cookie", "chatpal_token=" + tokens.issue(new CurrentUser(asha.getId(), asha.getUsername())));
        return headers;
    }
}
