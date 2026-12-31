package com.chatpal.live;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chatpal.common.ApiException;
import com.chatpal.live.ChatClient.Event;
import java.util.List;
import org.junit.jupiter.api.Test;

class LiveGroupChangesTest extends LiveTest {

    @Test
    void aNewGroupAppearsForItsMembers() throws Exception {
        ChatClient ravis = open(ravi);
        ChatClient meeras = open(meera);

        long trip = group(asha, ravi);

        Event event = ravis.next("CONVERSATION");
        assertThat(event.number("$.data.id")).isEqualTo(trip);
        assertThat(event.<String>get("$.data.title")).isEqualTo("Trip");
        assertThat(meeras.soon()).isEmpty();
    }

    @Test
    void aNewNameReachesEveryone() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ravis = open(ravi);

        conversations.renameGroup(trip, asha.getId(), "Goa");

        assertThat(ravis.next("CONVERSATION").<String>get("$.data.title")).isEqualTo("Goa");
    }

    @Test
    void addedPeopleGetTheGroupWithTheirOwnUnreadCount() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient ravis = open(ravi);
        ChatClient meeras = open(meera);
        ashas.sendMessage(trip, "Hello", "1");
        ravis.next("MESSAGE");

        conversations.addMembers(trip, asha.getId(), List.of(meera.getId()));

        assertThat(meeras.next("CONVERSATION").number("$.data.unread")).isZero();
        Event ravisView = ravis.next("CONVERSATION");
        assertThat(ravisView.number("$.data.unread")).isEqualTo(1);
        assertThat(ravisView.<List<?>>get("$.data.members")).hasSize(3);
    }

    @Test
    void removedPeopleLoseTheGroupAtOnce() throws Exception {
        long trip = group(asha, ravi, meera);
        ChatClient ashas = open(asha);
        ChatClient ravis = open(ravi);
        ChatClient meeras = open(meera);

        conversations.removeMember(trip, asha.getId(), meera.getId());

        assertThat(meeras.next("CONVERSATION_REMOVED").number("$.data.conversationId")).isEqualTo(trip);
        assertThat(ravis.next("CONVERSATION").<List<?>>get("$.data.members")).hasSize(2);
        ashas.sendMessage(trip, "Just us now", "1");
        ravis.next("MESSAGE");
        assertThat(meeras.soon()).isEmpty();
    }

    @Test
    void refusedChangesAreNotAnnounced() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);

        assertThatThrownBy(() -> conversations.renameGroup(trip, ravi.getId(), "Mine")).isInstanceOf(ApiException.class);

        assertThat(ashas.soon()).isEmpty();
    }

    @Test
    void changesAreAnnouncedOnlyOnceTheyAreSaved() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ravis = open(ravi);

        transaction.executeWithoutResult(status -> {
            conversations.renameGroup(trip, asha.getId(), "Never saved");
            status.setRollbackOnly();
        });

        assertThat(ravis.soon()).isEmpty();
        assertThat(reload(ravi, trip).title()).isEqualTo("Trip");
    }
}
