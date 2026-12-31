package com.chatpal.conversation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.ApiTest;
import com.chatpal.message.Message;
import com.chatpal.message.MessageRepository;
import com.chatpal.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class PrivateChatTest extends ApiTest {

    @Autowired
    private ConversationRepository conversations;
    @Autowired
    private MessageRepository messages;

    private User asha;
    private User ravi;

    @BeforeEach
    void createPeople() {
        asha = user("asha", "Asha K");
        ravi = user("ravi", "Ravi S");
    }

    @Test
    void isShownUnderTheOtherPersonsName() throws Exception {
        open(asha, ravi).andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("PRIVATE"))
                .andExpect(jsonPath("$.title").value("Ravi S"))
                .andExpect(jsonPath("$.unread").value(0))
                .andExpect(jsonPath("$.lastMessage").isEmpty())
                .andExpect(jsonPath("$.members[*].username", containsInAnyOrder("asha", "ravi")));

        open(ravi, asha).andExpect(jsonPath("$.title").value("Asha K"));
    }

    @Test
    void isTheSameChatWhoeverOpensIt() throws Exception {
        long first = idIn(open(asha, ravi));

        assertThat(idIn(open(asha, ravi))).isEqualTo(first);
        assertThat(idIn(open(ravi, asha))).isEqualTo(first);
    }

    @Test
    void needsSomeoneElse() throws Exception {
        open(asha, asha).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").isNotEmpty());
    }

    @Test
    void needsAnExistingPerson() throws Exception {
        as(asha, post("/api/conversations/private"), "{\"userId\": 0}").andExpect(status().isNotFound());
        as(asha, post("/api/conversations/private"), "{}").andExpect(status().isBadRequest());
    }

    @Test
    void appearsForTheOtherPersonOnlyOnceSomethingIsSaid() throws Exception {
        long chatId = idIn(open(asha, ravi));
        as(asha, get("/api/conversations")).andExpect(jsonPath("$", hasSize(1)));
        as(ravi, get("/api/conversations")).andExpect(jsonPath("$", hasSize(0)));

        messages.save(new Message(conversations.findById(chatId).orElseThrow(), asha, "Hello"));

        as(ravi, get("/api/conversations")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Asha K"))
                .andExpect(jsonPath("$[0].unread").value(1))
                .andExpect(jsonPath("$[0].lastMessage.content").value("Hello"));
    }

    @Test
    void cannotBeChangedLikeAGroup() throws Exception {
        User meera = user("meera", "Meera");
        String path = "/api/conversations/" + idIn(open(asha, ravi));

        as(asha, patch(path), "{\"name\": \"Us\"}")
                .andExpect(status().isBadRequest());
        as(asha, post(path + "/members"), "{\"userIds\": [" + meera.getId() + "]}").andExpect(status().isBadRequest());
        as(asha, delete(path + "/members/" + asha.getId()))
                .andExpect(status().isBadRequest());
    }

    private ResultActions open(User user, User other) throws Exception {
        return as(user, post("/api/conversations/private"), "{\"userId\": " + other.getId() + "}");
    }
}
