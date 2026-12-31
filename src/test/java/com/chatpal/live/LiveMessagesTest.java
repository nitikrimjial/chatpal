package com.chatpal.live;

import static org.assertj.core.api.Assertions.assertThat;

import com.chatpal.live.ChatClient.Event;
import com.chatpal.message.MessageService;
import com.chatpal.message.MessageView;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

class LiveMessagesTest extends LiveTest {

    @Autowired
    private MessageService messages;

    @Test
    void reachEveryMemberAndNobodyElse() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashaPhone = open(asha);
        ChatClient ashaLaptop = open(asha);
        ChatClient ravis = open(ravi);
        ChatClient meeras = open(meera);

        ashaPhone.sendMessage(trip, "  Booked! 🎉 <b>  ", "bubble-1");

        for (ChatClient client : List.of(ashaPhone, ashaLaptop, ravis)) {
            Event event = client.next("MESSAGE");
            assertThat(event.<String>get("$.data.message.content")).isEqualTo("Booked! 🎉 <b>");
            assertThat(event.<String>get("$.data.message.senderName")).isEqualTo("Asha K");
            assertThat(event.<String>get("$.data.message.sentAt")).endsWith("Z");
            assertThat(event.number("$.data.message.conversationId")).isEqualTo(trip);
            assertThat(event.number("$.data.message.seq")).isEqualTo(1);
            assertThat(event.<String>get("$.data.clientId")).isEqualTo("bubble-1");
        }
        assertThat(meeras.soon()).isEmpty();
        assertThat(contents(trip)).containsExactly("Booked! 🎉 <b>");
    }

    @Test
    void areUnreadForEveryoneButTheSender() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);

        ashas.sendMessage(trip, "Hello", "1");
        ashas.next("MESSAGE");

        assertThat(reload(asha, trip).unread()).isZero();
        assertThat(reload(ravi, trip).unread()).isEqualTo(1);
    }

    @Test
    void fromOutsidersAreRefused() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient meeras = open(meera);

        meeras.sendMessage(trip, "Let me in", "bubble-7");

        Event refusal = meeras.next("ERROR");
        assertThat(refusal.<String>get("$.data.clientId")).isEqualTo("bubble-7");
        assertThat(refusal.<String>get("$.data.detail")).isNotBlank();
        assertThat(ashas.soon()).isEmpty();
        assertThat(contents(trip)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 2001, 4000})
    void mustHaveAReasonableLength(int length) throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);

        ashas.sendMessage(trip, "क".repeat(length), "bubble-1");

        assertThat(ashas.next("ERROR").<String>get("$.data.clientId")).isEqualTo("bubble-1");
        assertThat(contents(trip)).isEmpty();
    }

    @Test
    void canBeAsLongAsTheLimit() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);

        ashas.sendMessage(trip, "क".repeat(2000), "1");

        assertThat(ashas.next("MESSAGE").<String>get("$.data.message.content")).hasSize(2000);
    }

    @Test
    void thatMakeNoSenseAreAnsweredWithAnError() throws Exception {
        ChatClient ashas = open(asha);

        ashas.send("/app/message.send", "not json");

        assertThat(ashas.next("ERROR").<String>get("$.data.detail")).isNotBlank();
    }

    @Test
    void sentQuicklyStayInOrder() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ashas = open(asha);
        ChatClient ravis = open(ravi);

        List<String> sent = new ArrayList<>();
        for (int i = 1; i <= 40; i++) {
            sent.add("message " + i);
            ashas.sendMessage(trip, "message " + i, "b" + i);
        }

        List<String> arrived = new ArrayList<>();
        for (int i = 1; i <= 40; i++) {
            arrived.add(ravis.next("MESSAGE").get("$.data.message.content"));
        }
        assertThat(arrived).isEqualTo(sent);
    }

    @Test
    void sentByTwoPeopleAtOnceAllArriveWithTheirOwnNumber() throws Exception {
        long trip = group(asha, ravi, meera);
        ChatClient ashas = open(asha);
        ChatClient ravis = open(ravi);
        ChatClient meeras = open(meera);

        for (int i = 0; i < 20; i++) {
            ashas.sendMessage(trip, "from Asha", "a" + i);
            ravis.sendMessage(trip, "from Ravi", "r" + i);
        }

        List<Long> numbers = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            numbers.add(meeras.next("MESSAGE").number("$.data.message.seq"));
        }
        assertThat(numbers).containsExactlyInAnyOrderElementsOf(LongStream.rangeClosed(1, 40).boxed().toList());
    }

    private List<String> contents(long conversationId) {
        return messages.history(conversationId, asha.getId(), null, null, 100).stream().map(MessageView::content).toList();
    }
}
