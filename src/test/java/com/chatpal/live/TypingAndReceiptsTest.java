package com.chatpal.live;

import static org.assertj.core.api.Assertions.assertThat;

import com.chatpal.conversation.ConversationView;
import com.chatpal.live.ChatClient.Event;
import org.junit.jupiter.api.Test;

class TypingAndReceiptsTest extends LiveTest {

    @Test
    void typingIsShownToTheOthers() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient ravis = open(ravi);
        ashas.soon();

        ashas.send("/app/typing", "{\"conversationId\": " + trip + "}");

        Event typing = ravis.next("TYPING");
        assertThat(typing.number("$.data.conversationId")).isEqualTo(trip);
        assertThat(typing.number("$.data.userId")).isEqualTo(asha.getId());
        assertThat(ashas.soon()).isEmpty();
    }

    @Test
    void typingFromOutsidersIsIgnored() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ravis = open(ravi);
        ChatClient meeras = open(meera);

        meeras.send("/app/typing", "{\"conversationId\": " + trip + "}");

        assertThat(ravis.soon()).isEmpty();
    }

    @Test
    void everyoneSeesHowFarSomeoneHasRead() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient ravis = open(ravi);
        send(ashas, trip, 3);

        read(ravis, trip, 2);

        for (ChatClient client : new ChatClient[] {ashas, ravis}) {
            Event receipt = client.next("READ");
            assertThat(receipt.number("$.data.conversationId")).isEqualTo(trip);
            assertThat(receipt.number("$.data.userId")).isEqualTo(ravi.getId());
            assertThat(receipt.number("$.data.lastReadSeq")).isEqualTo(2);
        }
        assertThat(reload(ravi, trip).unread()).isEqualTo(1);
    }

    @Test
    void receiptsNeverMoveBackwards() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient ravis = open(ravi);
        send(ashas, trip, 3);
        read(ravis, trip, 3);
        ashas.next("READ");

        read(ravis, trip, 1);
        read(ravis, trip, 3);

        assertThat(ashas.soon()).isEmpty();
        assertThat(lastReadBy(ravi.getId(), reload(asha, trip))).isEqualTo(3);
    }

    @Test
    void receiptsStopAtTheNewestMessage() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient ravis = open(ravi);
        send(ashas, trip, 2);

        read(ravis, trip, 999);

        assertThat(ashas.next("READ").number("$.data.lastReadSeq")).isEqualTo(2);
        send(ashas, trip, 1);
        assertThat(reload(ravi, trip).unread()).isEqualTo(1);
    }

    @Test
    void outsidersCannotMarkAnythingRead() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient meeras = open(meera);
        send(ashas, trip, 1);

        read(meeras, trip, 1);

        assertThat(ashas.soon()).isEmpty();
    }

    private static void send(ChatClient client, long conversationId, int count) throws Exception {
        for (int i = 0; i < count; i++) {
            client.sendMessage(conversationId, "Hello", "x");
            client.next("MESSAGE");
        }
    }

    private static void read(ChatClient client, long conversationId, long seq) {
        client.send("/app/read", "{\"conversationId\": " + conversationId + ", \"seq\": " + seq + "}");
    }

    private static long lastReadBy(long userId, ConversationView conversation) {
        return conversation.members().stream().filter(member -> member.userId() == userId).findFirst().orElseThrow().lastReadSeq();
    }
}
