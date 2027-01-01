package com.chatpal.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.ApiTest;
import com.chatpal.user.User;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

class MessageChangesTest extends ApiTest {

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
        asha = user("change_asha", "Asha K");
        ravi = user("change_ravi", "Ravi S");
        meera = user("change_meera", "Meera");
        chat = idIn(as(asha, post("/api/conversations/private"), "{\"userId\": " + ravi.getId() + "}"));
    }

    @Test
    void editingChangesTheTextForEveryone() throws Exception {
        long message = write(asha, "See you at 9");
        history(ravi).andExpect(jsonPath("$[0].editedAt").isEmpty());

        edit(asha, message, " See you at 10 ").andExpect(status().isNoContent());

        for (User person : List.of(asha, ravi)) {
            history(person).andExpect(jsonPath("$[*].content", contains("See you at 10")))
                    .andExpect(jsonPath("$[0].editedAt").isNotEmpty());
            as(person, get("/api/conversations")).andExpect(jsonPath("$[0].lastMessage.content").value("See you at 10"));
        }
    }

    @Test
    void editingToTheSameTextChangesNothing() throws Exception {
        long message = write(asha, "See you at 9");

        edit(asha, message, "See you at 9").andExpect(status().isNoContent());

        history(asha).andExpect(jsonPath("$[0].editedAt").isEmpty());
    }

    @Test
    void onlyTheWriterCanEdit() throws Exception {
        long message = write(asha, "See you at 9");

        edit(ravi, message, "Hacked").andExpect(status().isForbidden());
        edit(meera, message, "Hacked").andExpect(status().isNotFound());
        edit(asha, 0, "Hacked").andExpect(status().isNotFound());

        history(ravi).andExpect(jsonPath("$[0].content").value("See you at 9"));
    }

    @Test
    void editingStopsAfterFifteenMinutes() throws Exception {
        long message = write(asha, "See you at 9");
        sentMinutesAgo(message, 14);
        edit(asha, message, "See you at 10").andExpect(status().isNoContent());

        sentMinutesAgo(message, 16);
        edit(asha, message, "See you at 11").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("A message can only be edited for 15 minutes."));
    }

    @Test
    void anEditedMessageFollowsTheSameRulesAsANewOne() throws Exception {
        long message = write(asha, "See you at 9");

        edit(asha, message, "  ").andExpect(status().isBadRequest());
        edit(asha, message, "a".repeat(2001)).andExpect(status().isBadRequest());
        as(asha, patch("/api/messages/" + message), "{}").andExpect(status().isBadRequest());
    }

    @Test
    void deletingForEveryoneRemovesTheText() throws Exception {
        write(asha, "First");
        long message = write(asha, "secret plan");
        sentMinutesAgo(message, 600);

        remove(asha, message, "everyone").andExpect(status().isNoContent());
        remove(asha, message, "everyone").andExpect(status().isNoContent());

        for (User person : List.of(asha, ravi)) {
            history(person).andExpect(jsonPath("$[*].content", contains("First", "")))
                    .andExpect(jsonPath("$[*].deleted", contains(false, true)));
            as(person, get("/api/conversations")).andExpect(jsonPath("$[0].lastMessage.deleted").value(true))
                    .andExpect(jsonPath("$[0].lastMessage.content").value(""));
        }
        entityManager.flush();
        assertThat(jdbc.queryForObject("select count(*) from messages where content like '%secret plan%'", Integer.class)).isZero();
        edit(asha, message, "Back again").andExpect(status().isConflict());
    }

    @Test
    void onlyTheWriterCanDeleteForEveryone() throws Exception {
        long message = write(asha, "Keep me");

        remove(ravi, message, "everyone").andExpect(status().isForbidden());
        remove(meera, message, "everyone").andExpect(status().isNotFound());
        remove(meera, message, "me").andExpect(status().isNotFound());
        remove(asha, message, "nobody").andExpect(status().isBadRequest());
        as(asha, delete("/api/messages/" + message)).andExpect(status().isBadRequest());

        history(ravi).andExpect(jsonPath("$[0].content").value("Keep me"));
    }

    @Test
    void deletingForMeOnlyHidesItOnMySide() throws Exception {
        long message = write(asha, "Between us");

        remove(ravi, message, "me").andExpect(status().isNoContent());
        remove(ravi, message, "me").andExpect(status().isNoContent());

        history(ravi).andExpect(jsonPath("$[*].hidden", contains(true))).andExpect(jsonPath("$[0].content").value(""));
        as(ravi, get("/api/conversations")).andExpect(jsonPath("$[0].lastMessage.hidden").value(true))
                .andExpect(jsonPath("$[0].lastMessage.content").value(""));
        history(asha).andExpect(jsonPath("$[*].hidden", contains(false))).andExpect(jsonPath("$[0].content").value("Between us"));
        as(asha, get("/api/conversations")).andExpect(jsonPath("$[0].lastMessage.content").value("Between us"));
    }

    @Test
    void afterABlockMessagesCanBeDeletedButNotEdited() throws Exception {
        long message = write(asha, "Before the block");
        as(ravi, put("/api/blocks/" + asha.getId())).andExpect(status().isNoContent());

        edit(asha, message, "Getting through anyway").andExpect(status().isForbidden());
        remove(asha, message, "everyone").andExpect(status().isNoContent());

        history(ravi).andExpect(jsonPath("$[0].deleted").value(true));
    }

    private long write(User sender, String text) throws Exception {
        messages.send(chat, sender.getId(), text, null);
        List<Integer> ids = JsonPath.read(history(sender).andReturn().getResponse().getContentAsString(), "$[*].id");
        return ids.getLast();
    }

    private ResultActions history(User viewer) throws Exception {
        return as(viewer, get("/api/conversations/" + chat + "/messages")).andExpect(status().isOk());
    }

    private ResultActions edit(User user, long message, String text) throws Exception {
        return as(user, patch("/api/messages/" + message), "{\"content\": \"" + text + "\"}");
    }

    private ResultActions remove(User user, long message, String audience) throws Exception {
        return as(user, delete("/api/messages/" + message).param("for", audience));
    }

    private void sentMinutesAgo(long message, int minutes) {
        entityManager.flush();
        jdbc.update("update messages set sent_at = ? where id = ?",
                java.time.LocalDateTime.now(java.time.ZoneOffset.UTC).minusMinutes(minutes), message);
        entityManager.clear();
    }
}
