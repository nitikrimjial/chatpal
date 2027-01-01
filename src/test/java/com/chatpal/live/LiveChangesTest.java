package com.chatpal.live;

import static org.assertj.core.api.Assertions.assertThat;

import com.chatpal.live.ChatClient.Event;
import com.chatpal.message.MessageService;
import com.chatpal.message.MessageService.Audience;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class LiveChangesTest extends LiveTest {

    @Autowired
    private MessageService messages;

    @Test
    void editsAndDeletesReachEveryone() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient ravis = open(ravi);
        long id = write(ashas, ravis, trip, "See you at 9");

        messages.edit(id, asha.getId(), "See you at 10");
        for (ChatClient client : new ChatClient[] {ashas, ravis}) {
            Event event = client.next("MESSAGE_CHANGED");
            assertThat(event.number("$.data.id")).isEqualTo(id);
            assertThat(event.<String>get("$.data.content")).isEqualTo("See you at 10");
        }

        messages.delete(id, asha.getId(), Audience.EVERYONE);
        for (ChatClient client : new ChatClient[] {ashas, ravis}) {
            Event event = client.next("MESSAGE_CHANGED");
            assertThat(event.<Boolean>get("$.data.deleted")).isTrue();
            assertThat(event.<String>get("$.data.content")).isEmpty();
        }
    }

    /** The text of a later edit must not reach someone who deleted the message for themselves. */
    @Test
    void deletingForMeStaysWithMe() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient ravis = open(ravi);
        long id = write(ashas, ravis, trip, "See you at 9");

        messages.delete(id, ravi.getId(), Audience.ME);
        assertThat(ravis.next("MESSAGE_CHANGED").<Boolean>get("$.data.hidden")).isTrue();
        assertThat(ashas.soon()).isEmpty();

        messages.edit(id, asha.getId(), "See you at 10");
        ashas.next("MESSAGE_CHANGED");
        assertThat(ravis.soon()).isEmpty();
    }

    @Test
    void archivingAndDeletingAChatReachOnlyMyOwnPages() throws Exception {
        long chat = conversations.openPrivateChat(asha.getId(), ravi.getId()).id();
        ChatClient ravis = open(ravi);
        ChatClient ashas = open(asha);
        ravis.next("PRESENCE");
        write(ashas, ravis, chat, "Hello");

        conversations.setArchived(chat, asha.getId(), true);
        assertThat(ashas.next("CONVERSATION").<Boolean>get("$.data.archived")).isTrue();
        conversations.clear(chat, asha.getId());
        assertThat(ashas.next("CONVERSATION_REMOVED").number("$.data.conversationId")).isEqualTo(chat);

        assertThat(ravis.soon()).isEmpty();
    }

    private static long write(ChatClient sender, ChatClient other, long conversation, String text) throws Exception {
        sender.sendMessage(conversation, text, "1");
        other.next("MESSAGE");
        return sender.next("MESSAGE").number("$.data.message.id");
    }
}
