package com.chatpal.message;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.ApiTest;
import com.chatpal.conversation.Conversation;
import com.chatpal.conversation.ConversationMember;
import com.chatpal.conversation.ConversationMemberRepository;
import com.chatpal.conversation.ConversationRepository;
import com.chatpal.conversation.MemberRole;
import com.chatpal.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class MessageHistoryTest extends ApiTest {

    @Autowired
    private ConversationRepository conversations;
    @Autowired
    private ConversationMemberRepository members;
    @Autowired
    private MessageRepository messages;

    private User asha;
    private Conversation trip;

    @BeforeEach
    void fortyMessages() {
        asha = user("asha", "Asha K");
        trip = conversations.save(Conversation.group("Trip", asha));
        members.save(new ConversationMember(trip, asha, MemberRole.ADMIN));
        for (int i = 1; i <= 40; i++) {
            messages.save(new Message(trip, asha, "message " + i));
        }
    }

    @Test
    void startsWithTheThirtyNewestInReadingOrder() throws Exception {
        history(asha, "").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(30)))
                .andExpect(jsonPath("$[0].seq").value(11))
                .andExpect(jsonPath("$[29].seq").value(40))
                .andExpect(jsonPath("$[29].content").value("message 40"))
                .andExpect(jsonPath("$[29].senderId").value(asha.getId()))
                .andExpect(jsonPath("$[29].senderName").value("Asha K"))
                .andExpect(jsonPath("$[29].sentAt").value(endsWith("Z")));
    }

    @Test
    void loadsOlderMessagesInReadingOrder() throws Exception {
        history(asha, "?beforeSeq=11&limit=3").andExpect(jsonPath("$[*].seq", contains(8, 9, 10)));
        history(asha, "?beforeSeq=1").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void loadsMissedMessagesFromTheFirstOneMissed() throws Exception {
        history(asha, "?afterSeq=35&limit=3").andExpect(jsonPath("$[*].seq", contains(36, 37, 38)));
        history(asha, "?afterSeq=40").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void neverSendsMoreThanAHundredAtOnce() throws Exception {
        for (int i = 41; i <= 120; i++) {
            messages.save(new Message(trip, asha, "message " + i));
        }

        history(asha, "?limit=100000").andExpect(jsonPath("$", hasSize(100)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"?limit=0", "?limit=-1", "?limit=x", "?beforeSeq=9&afterSeq=3"})
    void refusesRequestsThatMakeNoSense(String query) throws Exception {
        history(asha, query).andExpect(status().isBadRequest());
    }

    @Test
    void isHiddenFromAnyoneOutsideTheConversation() throws Exception {
        User ravi = user("ravi", "Ravi S");

        history(ravi, "").andExpect(status().isNotFound());
        history(ravi, "?afterSeq=0").andExpect(status().isNotFound());
        as(asha, get("/api/conversations/0/messages")).andExpect(status().isNotFound());
    }

    private ResultActions history(User user, String query) throws Exception {
        return as(user, get("/api/conversations/" + trip.getId() + "/messages" + query));
    }
}
