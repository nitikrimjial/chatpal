package com.chatpal.conversation;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.ApiTest;
import com.chatpal.message.MessageService;
import com.chatpal.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

class ChatThemeTest extends ApiTest {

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
        asha = user("tint_asha", "Asha K");
        ravi = user("tint_ravi", "Ravi S");
        meera = user("tint_meera", "Meera");
        chat = idIn(as(asha, post("/api/conversations/private"), "{\"userId\": " + ravi.getId() + "}"));
        messages.send(chat, asha.getId(), "Hello", null);
    }

    @Test
    void aThemeIsOnlySeenByWhoeverChoseIt() throws Exception {
        list(asha).andExpect(jsonPath("$[0].theme").isEmpty());

        choose(asha, chat, "\"ROSE\"").andExpect(status().isNoContent());

        list(asha).andExpect(jsonPath("$[0].theme").value("ROSE"));
        list(ravi).andExpect(jsonPath("$[0].theme").isEmpty()).andExpect(content().string(not(containsString("ROSE"))));
    }

    @Test
    void eachPersonHasTheirOwn() throws Exception {
        choose(asha, chat, "\"ROSE\"");
        choose(ravi, chat, "\"MINT\"");

        list(asha).andExpect(jsonPath("$[0].theme").value("ROSE"));
        list(ravi).andExpect(jsonPath("$[0].theme").value("MINT"));
    }

    @Test
    void aChatCanGoBackToTheLookOfTheApp() throws Exception {
        choose(asha, chat, "\"ROSE\"");

        choose(asha, chat, "null").andExpect(status().isNoContent());

        list(asha).andExpect(jsonPath("$[0].theme").isEmpty());
    }

    @Test
    void onlyMembersCanChooseAndOnlyKnownNames() throws Exception {
        choose(meera, chat, "\"ROSE\"").andExpect(status().isNotFound());
        choose(asha, chat, "\"PLAID\"").andExpect(status().isBadRequest());

        list(asha).andExpect(jsonPath("$[0].theme").isEmpty());
    }

    @Test
    void aThemeSurvivesArchivingDeletingAndBlocking() throws Exception {
        choose(asha, chat, "\"ROSE\"");

        as(asha, put("/api/conversations/" + chat + "/archive")).andExpect(status().isNoContent());
        as(asha, delete("/api/conversations/" + chat + "/history")).andExpect(status().isNoContent());
        messages.send(chat, ravi.getId(), "Still there?", null);
        list(asha).andExpect(jsonPath("$[0].theme").value("ROSE"));

        as(ravi, put("/api/blocks/" + asha.getId())).andExpect(status().isNoContent());
        choose(asha, chat, "\"STONE\"").andExpect(status().isNoContent());
        list(asha).andExpect(jsonPath("$[0].theme").value("STONE"));
    }

    @Test
    void leavingAGroupForgetsItsTheme() throws Exception {
        long group = idIn(as(asha, post("/api/conversations/group"),
                "{\"name\": \"Trip\", \"memberIds\": [" + ravi.getId() + ", " + meera.getId() + "]}"));
        choose(ravi, group, "\"SUNSET\"").andExpect(status().isNoContent());

        as(ravi, delete("/api/conversations/" + group + "/members/" + ravi.getId())).andExpect(status().isNoContent());
        as(asha, post("/api/conversations/" + group + "/members"), "{\"userIds\": [" + ravi.getId() + "]}").andExpect(status().isOk());

        list(ravi).andExpect(jsonPath("$[?(@.id == " + group + ")].theme").value((Object) null));
    }

    @Test
    void aNameThatNoLongerExistsCountsAsNoChoice() throws Exception {
        entityManager.flush();
        jdbc.update("update conversation_members set theme = 'PLAID' where conversation_id = ?", chat);
        entityManager.clear();

        list(asha).andExpect(status().isOk()).andExpect(jsonPath("$[0].theme").isEmpty());
    }

    private ResultActions choose(User user, long conversation, String theme) throws Exception {
        return as(user, put("/api/conversations/" + conversation + "/theme"), "{\"theme\": " + theme + "}");
    }

    private ResultActions list(User user) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return as(user, get("/api/conversations"));
    }
}
