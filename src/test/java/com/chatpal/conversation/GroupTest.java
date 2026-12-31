package com.chatpal.conversation;

import static org.hamcrest.Matchers.contains;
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
import com.jayway.jsonpath.JsonPath;
import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class GroupTest extends ApiTest {

    @Autowired
    private ConversationRepository conversations;
    @Autowired
    private MessageRepository messages;

    private User asha;
    private User ravi;
    private User meera;

    @BeforeEach
    void createPeople() {
        asha = user("asha", "Asha K");
        ravi = user("ravi", "Ravi S");
        meera = user("meera", "Meera");
    }

    @Test
    void isRunByThePersonWhoCreatedIt() throws Exception {
        create(asha, "  Goa trip ", ravi, asha, ravi).andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("GROUP"))
                .andExpect(jsonPath("$.title").value("Goa trip"))
                .andExpect(jsonPath("$.members", hasSize(2)))
                .andExpect(jsonPath("$.members[?(@.role == 'ADMIN')].username", contains("asha")))
                .andExpect(jsonPath("$.members[?(@.role == 'MEMBER')].username", contains("ravi")));
        as(ravi, get("/api/conversations")).andExpect(jsonPath("$[*].title", contains("Goa trip")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void needsAName(String name) throws Exception {
        create(asha, name, ravi).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value("Enter a group name"));
    }

    @Test
    void nameHasALengthLimit() throws Exception {
        create(asha, "x".repeat(100), ravi).andExpect(status().isCreated());
        create(asha, "x".repeat(101), ravi).andExpect(status().isBadRequest());
    }

    @Test
    void needsAtLeastOneOtherPerson() throws Exception {
        create(asha, "Trip").andExpect(status().isBadRequest());
        create(asha, "Trip", asha).andExpect(status().isBadRequest());
    }

    @Test
    void needsExistingPeople() throws Exception {
        as(asha, post("/api/conversations/group"), "{\"name\": \"Trip\", \"memberIds\": [" + ravi.getId() + ", 0]}")
                .andExpect(status().isNotFound());
        as(asha, post("/api/conversations/group"), "{\"name\": \"Trip\", \"memberIds\": [null]}")
                .andExpect(status().isBadRequest());
        as(asha, post("/api/conversations/group"), "not json").andExpect(status().isBadRequest());
    }

    @Test
    void holdsFiftyPeople() throws Exception {
        User[] others = IntStream.rangeClosed(1, 49).mapToObj(i -> user("person" + i, "Person " + i)).toArray(User[]::new);
        long groupId = idIn(create(asha, "Full", others).andExpect(status().isCreated())
                .andExpect(jsonPath("$.members", hasSize(50))));

        add(asha, groupId, ravi).andExpect(status().isConflict());
        // Someone already in the group takes no extra place.
        add(asha, groupId, others[0]).andExpect(status().isOk()).andExpect(jsonPath("$.members", hasSize(50)));
    }

    @Test
    void cannotBeCreatedWithMoreThanFiftyPeople() throws Exception {
        User[] others = IntStream.rangeClosed(1, 50).mapToObj(i -> user("person" + i, "Person " + i)).toArray(User[]::new);

        create(asha, "Too many", others).andExpect(status().isConflict());
    }

    @Test
    void canBeRenamedByItsAdminOnly() throws Exception {
        long groupId = idIn(create(asha, "Trip", ravi));

        rename(ravi, groupId, "Ravi's trip").andExpect(status().isForbidden());
        rename(asha, groupId, " Goa ").andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Goa"));

        as(ravi, get("/api/conversations")).andExpect(jsonPath("$[0].title").value("Goa"));
    }

    @Test
    void newMembersAreAddedByTheAdminOnly() throws Exception {
        long groupId = idIn(create(asha, "Trip", ravi));

        add(ravi, groupId, meera).andExpect(status().isForbidden());
        as(meera, get("/api/conversations")).andExpect(jsonPath("$", hasSize(0)));

        add(asha, groupId, meera).andExpect(status().isOk())
                .andExpect(jsonPath("$.members[*].username", containsInAnyOrder("asha", "ravi", "meera")));
        as(meera, get("/api/conversations")).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void newMembersSeeEarlierMessagesButNotAsUnread() throws Exception {
        long groupId = idIn(create(asha, "Trip", ravi));
        messages.save(new Message(conversations.findById(groupId).orElseThrow(), asha, "Booked!"));

        add(asha, groupId, meera);

        as(meera, get("/api/conversations")).andExpect(jsonPath("$[0].unread").value(0));
        as(ravi, get("/api/conversations")).andExpect(jsonPath("$[0].unread").value(1));
        as(meera, get("/api/conversations/" + groupId + "/messages")).andExpect(jsonPath("$[*].content", contains("Booked!")));
    }

    @Test
    void membersAreRemovedByTheAdminOnly() throws Exception {
        long groupId = idIn(create(asha, "Trip", ravi, meera));

        remove(ravi, groupId, meera).andExpect(status().isForbidden());
        as(meera, get("/api/conversations")).andExpect(jsonPath("$", hasSize(1)));

        remove(asha, groupId, meera).andExpect(status().isNoContent());
        as(meera, get("/api/conversations")).andExpect(jsonPath("$", hasSize(0)));
        as(meera, get("/api/conversations/" + groupId + "/messages")).andExpect(status().isNotFound());
        // Two quick clicks on "remove" should not end in an error.
        remove(asha, groupId, meera).andExpect(status().isNoContent());
    }

    @Test
    void anyoneCanLeave() throws Exception {
        long groupId = idIn(create(asha, "Trip", ravi));

        remove(ravi, groupId, ravi).andExpect(status().isNoContent());

        as(ravi, get("/api/conversations")).andExpect(jsonPath("$", hasSize(0)));
        as(asha, get("/api/conversations")).andExpect(jsonPath("$[0].members[*].username", contains("asha")));
    }

    @Test
    void theLongestStandingMemberTakesOverFromAnAdminWhoLeaves() throws Exception {
        long groupId = idIn(create(asha, "Trip", meera));
        // Ravi has the lower id but joined later.
        add(asha, groupId, ravi);

        remove(asha, groupId, asha).andExpect(status().isNoContent());

        as(ravi, get("/api/conversations"))
                .andExpect(jsonPath("$[0].members[?(@.role == 'ADMIN')].username", contains("meera")));
    }

    @Test
    void theLastMemberCanLeave() throws Exception {
        long groupId = idIn(create(asha, "Trip", ravi));
        remove(asha, groupId, ravi);

        remove(asha, groupId, asha).andExpect(status().isNoContent());

        as(asha, get("/api/conversations")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void outsidersCannotTellWhetherItExists() throws Exception {
        long groupId = idIn(create(asha, "Trip", ravi));
        String missing = detailOf(rename(meera, 0, "Mine"));

        for (ResultActions attempt : new ResultActions[] {
                rename(meera, groupId, "Mine"), add(meera, groupId, meera),
                remove(meera, groupId, ravi), remove(meera, groupId, meera)}) {
            attempt.andExpect(status().isNotFound()).andExpect(jsonPath("$.detail").value(missing));
        }
        as(asha, get("/api/conversations")).andExpect(jsonPath("$[0].title").value("Trip"))
                .andExpect(jsonPath("$[0].members", hasSize(2)));
    }

    private ResultActions create(User creator, String name, User... others) throws Exception {
        return as(creator, post("/api/conversations/group"), "{\"name\": \"" + name + "\", \"memberIds\": " + ids(others) + "}");
    }

    private ResultActions rename(User user, long groupId, String name) throws Exception {
        return as(user, patch("/api/conversations/" + groupId), "{\"name\": \"" + name + "\"}");
    }

    private ResultActions add(User user, long groupId, User... others) throws Exception {
        return as(user, post("/api/conversations/" + groupId + "/members"), "{\"userIds\": " + ids(others) + "}");
    }

    private ResultActions remove(User user, long groupId, User other) throws Exception {
        return as(user, delete("/api/conversations/" + groupId + "/members/" + other.getId()));
    }

    private static String ids(User... people) {
        return Arrays.stream(people).map(user -> user.getId().toString()).collect(Collectors.joining(", ", "[", "]"));
    }

    private static String detailOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.detail");
    }
}
