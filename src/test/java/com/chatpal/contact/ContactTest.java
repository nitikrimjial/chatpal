package com.chatpal.contact;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.ApiTest;
import com.chatpal.user.User;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

class ContactTest extends ApiTest {

    @Autowired
    private JdbcTemplate jdbc;

    private User asha;
    private User ravi;

    @BeforeEach
    void createPeople() {
        asha = user("contact_asha", "Asha K");
        ravi = user("contact_ravi", "Ravi S");
    }

    @Test
    void isOnlyOnTheListOfWhoeverAddedThem() throws Exception {
        save(asha, ravi, " Bro ").andExpect(status().isOk()).andExpect(jsonPath("$.nickname").value("Bro"));

        list(asha).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(ravi.getId()))
                .andExpect(jsonPath("$[0].username").value("contact_ravi"))
                .andExpect(jsonPath("$[0].displayName").value("Ravi S"))
                .andExpect(jsonPath("$[0].photoVersion").value(0))
                .andExpect(jsonPath("$[0].nickname").value("Bro"));
        list(ravi).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void canBeRenamedAndLoseTheNameAgain() throws Exception {
        save(asha, ravi, "Bro");
        save(asha, ravi, "Ravi from work");
        list(asha).andExpect(jsonPath("$[*].nickname", contains("Ravi from work")));

        save(asha, ravi, "  ").andExpect(jsonPath("$.nickname").isEmpty());
        list(asha).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void showsInTheProfileOnlyToWhoeverAddedThem() throws Exception {
        profile(ravi, asha).andExpect(jsonPath("$.contact").value(false)).andExpect(jsonPath("$.nickname").isEmpty());
        save(asha, ravi, "Bro");

        profile(ravi, asha).andExpect(jsonPath("$.contact").value(true)).andExpect(jsonPath("$.nickname").value("Bro"));
        profile(ravi, ravi).andExpect(jsonPath("$.contact").value(false)).andExpect(jsonPath("$.nickname").isEmpty());
        profile(asha, ravi).andExpect(jsonPath("$.contact").value(false));
    }

    @Test
    void canBeRemoved() throws Exception {
        save(asha, ravi, "Bro");

        remove(asha, ravi).andExpect(status().isNoContent());
        remove(asha, ravi).andExpect(status().isNoContent());

        list(asha).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void mustBeAnotherExistingPerson() throws Exception {
        save(asha, asha, "Me").andExpect(status().isBadRequest());
        as(asha, put("/api/contacts/0"), "{}").andExpect(status().isNotFound());
    }

    @Test
    void hasANameOfAtMostSixtyCharacters() throws Exception {
        save(asha, ravi, "a".repeat(60)).andExpect(status().isOk());
        save(asha, ravi, "a".repeat(61)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Use 60 characters or fewer"));
    }

    @Test
    void stopsAtAThousand() throws Exception {
        entityManager.flush();
        jdbc.batchUpdate("insert into users (username, display_name, created_at) values (?, 'x', now(6))",
                IntStream.range(0, 1000).mapToObj(i -> new Object[] {"contact_many" + i}).toList());
        jdbc.update("insert into contacts (owner_id, person_id, created_at) "
                + "select ?, id, now(6) from users where username like 'contact\\_many%'", asha.getId());

        save(asha, ravi, "").andExpect(status().isConflict()).andExpect(jsonPath("$.detail").isNotEmpty());
    }

    private ResultActions save(User owner, User person, String nickname) throws Exception {
        return as(owner, put("/api/contacts/" + person.getId()), "{\"nickname\": \"" + nickname + "\"}");
    }

    private ResultActions remove(User owner, User person) throws Exception {
        return as(owner, delete("/api/contacts/" + person.getId()));
    }

    private ResultActions list(User owner) throws Exception {
        return as(owner, get("/api/contacts")).andExpect(status().isOk());
    }

    private ResultActions profile(User person, User viewer) throws Exception {
        return as(viewer, get("/api/users/" + person.getId() + "/profile"));
    }
}
