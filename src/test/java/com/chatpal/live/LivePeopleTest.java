package com.chatpal.live;

import static org.assertj.core.api.Assertions.assertThat;

import com.chatpal.contact.BlockService;
import com.chatpal.contact.ContactService;
import com.chatpal.live.ChatClient.Event;
import com.chatpal.profile.ProfileForm;
import com.chatpal.profile.ProfileService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class LivePeopleTest extends LiveTest {

    @Autowired
    private ProfileService profiles;
    @Autowired
    private ContactService contacts;
    @Autowired
    private BlockService blocks;

    @Test
    void aNewNameReachesThePersonAndEveryoneTheyShareAChatWith() throws Exception {
        group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient ravis = open(ravi);
        ChatClient meeras = open(meera);

        profiles.change(asha.getId(), new ProfileForm("Asha Kumar", "", List.of()));

        for (ChatClient client : List.of(ashas, ravis)) {
            Event event = client.next("PROFILE");
            assertThat(event.number("$.data.userId")).isEqualTo(asha.getId());
            assertThat(event.<String>get("$.data.displayName")).isEqualTo("Asha Kumar");
            assertThat(event.number("$.data.photoVersion")).isZero();
        }
        assertThat(meeras.soon()).isEmpty();
    }

    @Test
    void contactsStayBetweenTheOwnersOwnPages() throws Exception {
        group(asha, ravi);
        ChatClient ravis = open(ravi);
        ChatClient ashas = open(asha);
        ravis.next("PRESENCE");

        contacts.save(asha.getId(), ravi.getId(), "Bro");
        ashas.next("PEOPLE");
        contacts.remove(asha.getId(), ravi.getId());
        ashas.next("PEOPLE");

        assertThat(ravis.soon()).isEmpty();
    }

    @Test
    void aBlockMakesBothPagesLoadAgain() throws Exception {
        ChatClient ashas = open(asha);
        ChatClient ravis = open(ravi);

        blocks.block(asha.getId(), ravi.getId());
        ashas.next("PEOPLE");
        ravis.next("PEOPLE");
        blocks.unblock(asha.getId(), ravi.getId());
        ashas.next("PEOPLE");
        ravis.next("PEOPLE");
    }

    @Test
    void blockedPeopleHearNothingAboutEachOther() throws Exception {
        long chat = conversations.openPrivateChat(asha.getId(), ravi.getId()).id();
        group(asha, ravi, meera);
        ChatClient ravis = open(ravi);
        ravis.sendMessage(chat, "Hello", "1");
        ravis.next("MESSAGE");
        blocks.block(asha.getId(), ravi.getId());
        ravis.next("PEOPLE");

        ChatClient ashas = open(asha);
        ashas.send("/app/typing", "{\"conversationId\": " + chat + "}");
        ashas.send("/app/read", "{\"conversationId\": " + chat + ", \"seq\": 1}");
        profiles.change(asha.getId(), new ProfileForm("Asha Kumar", "", List.of()));
        ashas.next("PROFILE");

        assertThat(ravis.soon()).isEmpty();
        assertThat(reload(asha, chat).unread()).isZero();
    }
}
