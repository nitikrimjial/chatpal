package com.chatpal.conversation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.ApiTest;
import com.chatpal.message.Message;
import com.chatpal.message.MessageRepository;
import com.chatpal.user.User;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ConversationListTest extends ApiTest {

    @Autowired
    private ConversationRepository conversations;
    @Autowired
    private ConversationMemberRepository members;
    @Autowired
    private MessageRepository messages;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private User asha;
    private User ravi;

    @BeforeEach
    void createPeople() {
        asha = user("asha", "Asha K");
        ravi = user("ravi", "Ravi S");
    }

    @Test
    void isEmptyForSomeoneNew() throws Exception {
        as(asha, get("/api/conversations")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void putsTheLatestActivityFirst() throws Exception {
        Conversation older = group("Older");
        group("Newer, nothing said");
        messages.save(new Message(older, ravi, "Anyone here?"));

        as(asha, get("/api/conversations")).andExpect(jsonPath("$[*].title", contains("Older", "Newer, nothing said")));
    }

    @Test
    void showsTheLastMessageAndUnreadCount() throws Exception {
        Conversation trip = group("Trip");
        messages.save(new Message(trip, asha, "First"));
        messages.save(new Message(trip, ravi, "Second"));
        messages.save(new Message(trip, ravi, "Third"));
        members.findById(new MemberId(trip.getId(), asha.getId())).orElseThrow().markReadUpTo(1);

        as(asha, get("/api/conversations"))
                .andExpect(jsonPath("$[0].lastSeq").value(3))
                .andExpect(jsonPath("$[0].createdAt").value(trip.getCreatedAt().toString()))
                .andExpect(jsonPath("$[0].unread").value(2))
                .andExpect(jsonPath("$[0].lastMessage.content").value("Third"))
                .andExpect(jsonPath("$[0].lastMessage.senderName").value("Ravi S"))
                .andExpect(jsonPath("$[0].members[?(@.username == 'asha')].lastReadSeq", contains(1)));
    }

    @Test
    void takesNoMoreQueriesWhenThereAreMoreConversations() throws Exception {
        messages.save(new Message(group("One"), ravi, "Hi"));
        long queriesForOne = queriesToLoadList();
        for (int i = 0; i < 5; i++) {
            messages.save(new Message(group("Group " + i), user("person" + i, "Person " + i), "Hi"));
        }

        assertThat(queriesToLoadList()).isEqualTo(queriesForOne);
    }

    private long queriesToLoadList() throws Exception {
        entityManager.flush();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            as(asha, get("/api/conversations")).andExpect(status().isOk());
            return statistics.getPrepareStatementCount();
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    private Conversation group(String name) {
        Conversation group = conversations.save(Conversation.group(name, asha));
        members.save(new ConversationMember(group, asha, MemberRole.ADMIN));
        members.save(new ConversationMember(group, ravi, MemberRole.MEMBER));
        return group;
    }
}
