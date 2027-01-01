package com.chatpal.message;

import static org.assertj.core.api.Assertions.assertThat;

import com.chatpal.conversation.Conversation;
import com.chatpal.conversation.ConversationRepository;
import com.chatpal.user.User;
import com.chatpal.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Limit;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class MessageRepositoryTest {

    @Autowired
    private UserRepository users;
    @Autowired
    private ConversationRepository conversations;
    @Autowired
    private MessageRepository messages;
    @Autowired
    private EntityManager entityManager;

    private Conversation trip;

    @BeforeEach
    void fiveMessagesInTripAndOneElsewhere() {
        User asha = users.save(new User("asha", "Asha", "hash"));
        trip = conversations.save(Conversation.group("Trip", asha));
        Conversation other = conversations.save(Conversation.group("Other", asha));
        for (int i = 1; i <= 5; i++) {
            messages.save(new Message(trip, asha, "trip " + i));
        }
        messages.save(new Message(other, asha, "other 1"));
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void loadsOlderMessagesNewestFirst() {
        assertThat(messages.findByConversationIdAndSeqGreaterThanAndSeqLessThanOrderBySeqDesc(trip.getId(), 0, 5, Limit.of(3)))
                .extracting(Message::getContent)
                .containsExactly("trip 4", "trip 3", "trip 2");
    }

    @Test
    void loadsMissedMessagesOldestFirst() {
        assertThat(messages.findByConversationIdAndSeqGreaterThanOrderBySeqAsc(trip.getId(), 3, Limit.of(30)))
                .extracting(Message::getContent)
                .containsExactly("trip 4", "trip 5");
    }
}
