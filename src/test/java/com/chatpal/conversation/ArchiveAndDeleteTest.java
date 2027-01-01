package com.chatpal.conversation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.ApiTest;
import com.chatpal.message.MessageService;
import com.chatpal.user.User;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

class ArchiveAndDeleteTest extends ApiTest {

    @Autowired
    private MessageService messages;
    @Autowired
    private JdbcTemplate jdbc;

    private User asha;
    private User ravi;
    private User meera;
    private long chat;

    @BeforeEach
    void startChat() throws Exception {
        asha = user("tidy_asha", "Asha K");
        ravi = user("tidy_ravi", "Ravi S");
        meera = user("tidy_meera", "Meera");
        chat = idIn(as(asha, post("/api/conversations/private"), "{\"userId\": " + ravi.getId() + "}"));
    }

    @Test
    void archivingOnlyChangesMyOwnList() throws Exception {
        write(asha, "Hello");

        archive(asha).andExpect(status().isNoContent());
        write(ravi, "Still there?");

        list(asha).andExpect(jsonPath("$[0].archived").value(true)).andExpect(jsonPath("$[0].unread").value(1));
        list(ravi).andExpect(jsonPath("$[0].archived").value(false));

        as(asha, delete("/api/conversations/" + chat + "/archive")).andExpect(status().isNoContent());
        list(asha).andExpect(jsonPath("$[0].archived").value(false));
    }

    @Test
    void onlyMembersCanArchiveOrDelete() throws Exception {
        archive(meera).andExpect(status().isNotFound());
        as(meera, delete("/api/conversations/" + chat + "/archive")).andExpect(status().isNotFound());
        clear(meera).andExpect(status().isNotFound());
    }

    @Test
    void deletingAChatOnlyEmptiesMySide() throws Exception {
        write(asha, "One");
        write(ravi, "Two");

        clear(asha).andExpect(status().isNoContent());

        list(asha).andExpect(jsonPath("$", hasSize(0)));
        history(asha).andExpect(jsonPath("$", hasSize(0)));
        as(asha, get("/api/conversations/" + chat + "/messages").param("afterSeq", "0")).andExpect(jsonPath("$", hasSize(0)));
        as(asha, get("/api/conversations/" + chat + "/messages").param("beforeSeq", "3")).andExpect(jsonPath("$", hasSize(0)));
        list(ravi).andExpect(jsonPath("$[0].lastMessage.content").value("Two"));
        history(ravi).andExpect(jsonPath("$[*].content", contains("One", "Two")));
    }

    /** Otherwise the ticks would claim that the messages were read. */
    @Test
    void deletingAChatDoesNotTellTheOtherThatItWasRead() throws Exception {
        write(ravi, "Did you see this?");

        clear(asha);

        list(ravi).andExpect(jsonPath("$[0].members[?(@.userId == " + asha.getId() + ")].lastReadSeq", contains(0)));
    }

    @Test
    void aDeletedChatComesBackWithOnlyTheNewMessages() throws Exception {
        write(asha, "Old");
        archive(asha);
        clear(asha);

        write(ravi, "New");

        list(asha).andExpect(jsonPath("$[0].lastMessage.content").value("New")).andExpect(jsonPath("$[0].unread").value(1))
                .andExpect(jsonPath("$[0].archived").value(false));
        history(asha).andExpect(jsonPath("$[*].content", contains("New")));
    }

    @Test
    void aDeletedChatCanBeOpenedAgain() throws Exception {
        write(asha, "Old");
        clear(asha);

        as(asha, post("/api/conversations/private"), "{\"userId\": " + ravi.getId() + "}").andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(chat)).andExpect(jsonPath("$.lastMessage").isEmpty())
                .andExpect(jsonPath("$.unread").value(0));
    }

    @Test
    void anEmptyChatCanBeDeletedToo() throws Exception {
        list(asha).andExpect(jsonPath("$", hasSize(1)));

        clear(asha).andExpect(status().isNoContent());

        list(asha).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void messagesAreGoneOnceBothHaveDeletedThem() throws Exception {
        write(asha, "One");
        write(ravi, "Two");
        int first = JsonPath.read(history(asha).andReturn().getResponse().getContentAsString(), "$[0].id");
        as(ravi, delete("/api/messages/" + first).param("for", "me")).andExpect(status().isNoContent());
        clear(asha);
        write(ravi, "Three");
        assertThat(stored()).isEqualTo(3);

        clear(ravi);

        assertThat(stored()).isEqualTo(1);
        history(asha).andExpect(jsonPath("$[*].content", contains("Three")));
        clear(asha);
        assertThat(stored()).isZero();
        write(asha, "Fresh start");
        history(ravi).andExpect(jsonPath("$[*].seq", contains(4)));
    }

    @Test
    void messagesFromADeletedChatCannotBeChanged() throws Exception {
        write(asha, "Old");
        int old = JsonPath.read(history(asha).andReturn().getResponse().getContentAsString(), "$[0].id");
        clear(asha);

        as(asha, delete("/api/messages/" + old).param("for", "everyone")).andExpect(status().isNotFound());
    }

    @Test
    void groupsAreLeftInsteadOfDeleted() throws Exception {
        long group = idIn(as(asha, post("/api/conversations/group"), "{\"name\": \"Trip\", \"memberIds\": [" + ravi.getId() + "]}"));

        as(asha, delete("/api/conversations/" + group + "/history")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Leave the group instead."));
        as(asha, put("/api/conversations/" + group + "/archive")).andExpect(status().isNoContent());
    }

    private int stored() {
        entityManager.flush();
        return jdbc.queryForObject("select count(*) from messages where conversation_id = ?", Integer.class, chat);
    }

    private void write(User sender, String text) {
        messages.send(chat, sender.getId(), text, null);
    }

    private ResultActions archive(User user) throws Exception {
        return as(user, put("/api/conversations/" + chat + "/archive"));
    }

    private ResultActions clear(User user) throws Exception {
        return as(user, delete("/api/conversations/" + chat + "/history"));
    }

    private ResultActions list(User user) throws Exception {
        return as(user, get("/api/conversations"));
    }

    private ResultActions history(User user) throws Exception {
        return as(user, get("/api/conversations/" + chat + "/messages")).andExpect(status().isOk());
    }
}
