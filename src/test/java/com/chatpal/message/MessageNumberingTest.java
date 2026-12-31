package com.chatpal.message;

import static org.assertj.core.api.Assertions.assertThat;

import com.chatpal.conversation.Conversation;
import com.chatpal.conversation.ConversationRepository;
import com.chatpal.user.User;
import com.chatpal.user.UserRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.LongStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Limit;
import org.springframework.transaction.support.TransactionTemplate;

/** Uses real, committed transactions, so it cleans up after itself instead of rolling back. */
@SpringBootTest
class MessageNumberingTest {

    private static final int SENDERS = 5;
    private static final int MESSAGES_EACH = 10;

    @Autowired
    private UserRepository users;
    @Autowired
    private ConversationRepository conversations;
    @Autowired
    private MessageRepository messages;
    @Autowired
    private TransactionTemplate transaction;

    private User asha;
    private Conversation chat;

    @AfterEach
    void removeCommittedRows() {
        transaction.executeWithoutResult(status -> {
            messages.deleteAll(messages.findByConversationIdAndSeqGreaterThanOrderBySeqAsc(chat.getId(), 0, Limit.unlimited()));
            conversations.deleteById(chat.getId());
            users.deleteById(asha.getId());
        });
    }

    @Test
    void messagesSentAtTheSameMomentGetNumbersWithoutGapsOrRepeats() throws Exception {
        asha = users.save(new User("numbering_test", "Asha", "hash"));
        chat = conversations.save(Conversation.group("Busy", asha));

        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(SENDERS)) {
            List<Future<?>> senders = new ArrayList<>();
            for (int s = 0; s < SENDERS; s++) {
                senders.add(pool.submit(() -> {
                    start.await();
                    for (int m = 0; m < MESSAGES_EACH; m++) {
                        transaction.executeWithoutResult(status -> {
                            Conversation locked = conversations.findLockedById(chat.getId()).orElseThrow();
                            messages.save(new Message(locked, asha, "hi"));
                        });
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> sender : senders) {
                sender.get();
            }
        }

        assertThat(messages.findByConversationIdAndSeqGreaterThanOrderBySeqAsc(chat.getId(), 0, Limit.unlimited()))
                .extracting(Message::getSeq)
                .containsExactlyElementsOf(LongStream.rangeClosed(1, 50).boxed().toList());
        assertThat(conversations.findById(chat.getId()).orElseThrow().getLastSeq()).isEqualTo(50);
    }
}
