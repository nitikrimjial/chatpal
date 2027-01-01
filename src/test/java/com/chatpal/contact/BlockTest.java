package com.chatpal.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.ApiTest;
import com.chatpal.common.ApiException;
import com.chatpal.conversation.ConversationService;
import com.chatpal.message.MessageService;
import com.chatpal.user.ProfileLink;
import com.chatpal.user.User;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** Asha blocks Ravi. */
class BlockTest extends ApiTest {

    @Autowired
    private MessageService messages;
    @Autowired
    private ConversationService conversations;

    private User asha;
    private User ravi;
    private User meera;

    @BeforeEach
    void createPeople() {
        asha = interesting(user("block_asha", "Asha K"));
        ravi = interesting(user("block_ravi", "Ravi S"));
        meera = user("block_meera", "Meera");
    }

    @Test
    void isOnlyListedForWhoeverBlocked() throws Exception {
        block();
        block();

        as(asha, get("/api/blocks")).andExpect(jsonPath("$[*].username", contains("block_ravi")))
                .andExpect(jsonPath("$[0].id").value(ravi.getId())).andExpect(jsonPath("$[0].displayName").value("Ravi S"));
        as(ravi, get("/api/blocks")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void mustBeAnotherExistingPerson() throws Exception {
        as(asha, put("/api/blocks/" + asha.getId())).andExpect(status().isBadRequest());
        as(asha, put("/api/blocks/0")).andExpect(status().isNotFound());
    }

    @Test
    void stopsPrivateMessagesBothWays() throws Exception {
        long chat = openChat(asha, ravi);
        block();

        assertThatThrownBy(() -> messages.send(chat, ravi.getId(), "Hello", "1")).isInstanceOf(ApiException.class)
                .hasMessage("You can't message this person.");
        assertThatThrownBy(() -> messages.send(chat, asha.getId(), "Hello", "1")).isInstanceOf(ApiException.class)
                .hasMessage("You blocked this person. Unblock them to send a message.");
    }

    @Test
    void keepsTheChatAndItsMessages() throws Exception {
        long chat = openChat(asha, ravi);
        messages.send(chat, asha.getId(), "From before", "1");
        block();

        for (User person : List.of(asha, ravi)) {
            as(person, get("/api/conversations")).andExpect(jsonPath("$[*].id", contains((int) chat)));
            as(person, get("/api/conversations/" + chat + "/messages")).andExpect(jsonPath("$[*].content", contains("From before")));
        }
    }

    /** Otherwise reloading the page would show whether a message was read after the block. */
    @Test
    void hidesHowFarTheOtherHasReadInAPrivateChat() throws Exception {
        long chat = openChat(asha, ravi);
        messages.send(chat, ravi.getId(), "Did you see this?", "1");
        block();
        conversations.markRead(chat, asha.getId(), 1);

        as(ravi, get("/api/conversations"))
                .andExpect(jsonPath("$[0].members[?(@.userId == " + asha.getId() + ")].lastReadSeq", contains(0)));
        as(asha, get("/api/conversations")).andExpect(jsonPath("$[0].unread").value(0));
    }

    @Test
    void stopsNewChats() throws Exception {
        block();

        tryToOpenChat(ravi, asha).andExpect(status().isNotFound());
        tryToOpenChat(asha, ravi).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You blocked this person. Unblock them first."));
    }

    @Test
    void stopsAddingEachOtherToGroups() throws Exception {
        block();

        for (User[] pair : new User[][] {{asha, ravi}, {ravi, asha}}) {
            as(pair[0], post("/api/conversations/group"), "{\"name\": \"Trip\", \"memberIds\": [%d, %d]}"
                    .formatted(pair[1].getId(), meera.getId())).andExpect(status().is4xxClientError());
            long group = group(pair[0], meera);
            as(pair[0], post("/api/conversations/" + group + "/members"), "{\"userIds\": [" + pair[1].getId() + "]}")
                    .andExpect(status().is4xxClientError());
        }
    }

    @Test
    void leavesGroupsTheyAlreadyShareAlone() throws Exception {
        long trip = group(asha, ravi, meera);
        block();

        messages.send(trip, ravi.getId(), "Still here", "1");

        as(asha, get("/api/conversations/" + trip + "/messages")).andExpect(jsonPath("$[*].content", contains("Still here")));
        as(asha, post("/api/conversations/" + trip + "/members"), "{\"userIds\": [" + ravi.getId() + "]}")
                .andExpect(status().isOk());
    }

    @Test
    void hidesEachFromTheOthersSearch() throws Exception {
        block();

        for (User[] pair : new User[][] {{asha, ravi}, {ravi, asha}}) {
            as(pair[0], get("/api/users").param("q", pair[1].getUsername())).andExpect(jsonPath("$", hasSize(0)));
        }
        as(meera, get("/api/users").param("q", "block_")).andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void looksToTheBlockedPersonAsIfTheAccountWereGone() throws Exception {
        String missing = as(ravi, get("/api/users/0/profile")).andReturn().getResponse().getContentAsString();
        block();

        String answer = profile(asha, ravi).andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();

        assertThat(answer.replace("/" + asha.getId() + "/", "/0/")).isEqualTo(missing);
        photo(asha, ravi).andExpect(status().isNotFound());
    }

    @Test
    void leavesOnlyTheNameForWhoeverBlocked() throws Exception {
        block();

        profile(ravi, asha).andExpect(status().isOk()).andExpect(jsonPath("$.blocked").value(true))
                .andExpect(jsonPath("$.displayName").value("Ravi S"))
                .andExpect(jsonPath("$.photoVersion").value(0))
                .andExpect(jsonPath("$.about").value("")).andExpect(jsonPath("$.links", hasSize(0)));
        photo(ravi, asha).andExpect(status().isNotFound());
        profile(ravi, meera).andExpect(jsonPath("$.blocked").value(false)).andExpect(jsonPath("$.about").value("Hello there"));
    }

    @Test
    void hidesPhotosAndLastSeenInChatsAndContacts() throws Exception {
        long trip = group(meera, asha, ravi);
        as(ravi, put("/api/contacts/" + asha.getId()), "{}").andExpect(status().isOk());
        block();

        for (User[] pair : new User[][] {{asha, ravi}, {ravi, asha}}) {
            String other = "$[0].members[?(@.userId == " + pair[1].getId() + ")]";
            as(pair[0], get("/api/conversations")).andExpect(jsonPath("$[0].id").value(trip))
                    .andExpect(jsonPath(other + ".photoVersion", contains(0)))
                    .andExpect(jsonPath(other + ".lastSeenAt", contains((Object) null)))
                    .andExpect(jsonPath(other + ".online", contains(false)));
        }
        as(ravi, get("/api/contacts")).andExpect(jsonPath("$[0].photoVersion").value(0));
        as(meera, get("/api/conversations")).andExpect(jsonPath("$[0].members[*].photoVersion", containsInAnyOrder(0, 1, 1)));
    }

    @Test
    void canBeUndone() throws Exception {
        block();

        as(asha, delete("/api/blocks/" + ravi.getId())).andExpect(status().isNoContent());
        as(asha, delete("/api/blocks/" + ravi.getId())).andExpect(status().isNoContent());

        profile(asha, ravi).andExpect(status().isOk());
        photo(asha, ravi).andExpect(status().isOk()).andExpect(content().string("picture"));
        messages.send(openChat(ravi, asha), ravi.getId(), "Hello again", "1");
    }

    @Test
    void canOnlyBeUndoneByWhoeverBlocked() throws Exception {
        block();

        as(ravi, delete("/api/blocks/" + asha.getId())).andExpect(status().isNoContent());

        profile(asha, ravi).andExpect(status().isNotFound());
    }

    private void block() throws Exception {
        as(asha, put("/api/blocks/" + ravi.getId())).andExpect(status().isNoContent());
    }

    private User interesting(User user) {
        user.changeProfile(user.getDisplayName(), "Hello there", List.of(new ProfileLink("Blog", "https://blog.example")));
        user.photoAdded();
        user.setLastSeenAt(Instant.parse("2026-12-31T10:00:00Z"));
        entityManager.flush();
        entityManager.createNativeQuery("insert into profile_photos (user_id, image) values (:id, 'picture')")
                .setParameter("id", user.getId()).executeUpdate();
        return user;
    }

    private ResultActions profile(User person, User viewer) throws Exception {
        return as(viewer, get("/api/users/" + person.getId() + "/profile"));
    }

    private ResultActions photo(User person, User viewer) throws Exception {
        return as(viewer, get("/api/users/" + person.getId() + "/photo"));
    }

    private ResultActions tryToOpenChat(User user, User other) throws Exception {
        return as(user, post("/api/conversations/private"), "{\"userId\": " + other.getId() + "}");
    }

    private long openChat(User user, User other) throws Exception {
        return idIn(tryToOpenChat(user, other).andExpect(status().isOk()));
    }

    private long group(User creator, User... others) throws Exception {
        List<Long> ids = List.of(others).stream().map(User::getId).toList();
        return idIn(as(creator, post("/api/conversations/group"), "{\"name\": \"Trip\", \"memberIds\": " + ids + "}")
                .andExpect(status().isCreated()));
    }
}
