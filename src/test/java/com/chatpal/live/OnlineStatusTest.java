package com.chatpal.live;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.chatpal.live.ChatClient.Event;
import com.chatpal.presence.PresenceService;
import com.chatpal.security.CurrentUser;
import com.chatpal.security.JwtService;
import com.chatpal.user.User;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class OnlineStatusTest extends LiveTest {

    @Autowired
    private JwtService tokens;
    @Autowired
    private PresenceService presence;

    @Test
    void isSentToPeopleWhoShareAConversation() throws Exception {
        group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient meeras = open(meera);

        open(ravi);

        Event event = ashas.next("PRESENCE");
        assertThat(event.number("$.data.userId")).isEqualTo(ravi.getId());
        assertThat(event.<Boolean>get("$.data.online")).isTrue();
        assertThat(meeras.soon()).isEmpty();
    }

    @Test
    void endsWithTheTimeSomeoneWasLastSeen() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient ravis = open(ravi);
        ashas.next("PRESENCE");

        ravis.close();

        Event event = ashas.next("PRESENCE");
        assertThat(event.<Boolean>get("$.data.online")).isFalse();
        Instant lastSeen = Instant.parse(event.get("$.data.lastSeenAt"));
        assertThat(lastSeen).isCloseTo(Instant.now(), within(10, ChronoUnit.SECONDS));
        assertThat(users.findById(ravi.getId()).orElseThrow().getLastSeenAt()).isEqualTo(lastSeen);
        assertThat(statusOf(ravi, trip)).containsExactly(false, lastSeen.toString());
    }

    @Test
    void lastsUntilTheLastTabIsClosed() throws Exception {
        group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient phone = open(ravi);
        ashas.next("PRESENCE");
        ChatClient laptop = open(ravi);

        phone.close();
        assertThat(ashas.soon()).isEmpty();

        laptop.close();
        assertThat(ashas.next("PRESENCE").<Boolean>get("$.data.online")).isFalse();
    }

    @Test
    void doesNotFlickerWhenThePageIsReloaded() throws Exception {
        group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient before = open(ravi);
        ashas.next("PRESENCE");

        before.close();
        open(ravi);

        assertThat(ashas.soon()).isEmpty();
    }

    @Test
    void isPartOfTheConversationList() throws Exception {
        long trip = group(asha, ravi);
        assertThat(statusOf(ravi, trip).getFirst()).isEqualTo(false);
        ChatClient ashas = open(asha);
        open(ravi);
        ashas.next("PRESENCE");

        assertThat(statusOf(ravi, trip).getFirst()).isEqualTo(true);
    }

    @Test
    void ignoresAConnectionThatIsReportedAfterItHasAlreadyEnded() throws Exception {
        presence.disconnected(ravi.getId(), "page");
        presence.connected(ravi.getId(), "page");
        TimeUnit.MILLISECONDS.sleep(200);

        assertThat(presence.isOnline(ravi.getId())).isFalse();
    }

    /** "online" and "lastSeenAt", as Asha's page loads them. */
    private List<Object> statusOf(User user, long conversationId) throws Exception {
        String token = tokens.issue(new CurrentUser(asha.getId(), asha.getUsername()), 0);
        String json = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/conversations"))
                        .header("Cookie", "chatpal_token=" + token).build(),
                HttpResponse.BodyHandlers.ofString()).body();
        String member = "$[?(@.id == " + conversationId + ")].members[?(@.userId == " + user.getId() + ")]";
        List<Object> online = JsonPath.read(json, member + ".online");
        List<Object> lastSeen = JsonPath.read(json, member + ".lastSeenAt");
        return Stream.concat(online.stream(), lastSeen.stream()).toList();
    }
}
