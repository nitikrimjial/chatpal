package com.chatpal.user;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

class UserSearchTest extends ApiTest {

    private User asha;

    @BeforeEach
    void createSearcher() {
        asha = user("zz_asha", "Asha");
    }

    @Test
    void findsPeopleByTheStartOfTheirUsernameInAnyCase() throws Exception {
        user("zz_ravi", "Ravi");
        user("zz_ramesh", "Ramesh");
        user("zz_meera", "zz_ra");

        search(" ZZ_RA ").andExpect(status().isOk())
                .andExpect(jsonPath("$[*].username", contains("zz_ramesh", "zz_ravi")))
                .andExpect(jsonPath("$[1].displayName").value("Ravi"))
                .andExpect(jsonPath("$[1].id").isNumber());
    }

    @Test
    void sendsNothingButTheNamesIdAndPhotoVersion() throws Exception {
        user("zz_ravi", "Ravi");

        search("zz_ravi").andExpect(jsonPath("$[0].length()").value(4));
    }

    @Test
    void leavesOutThePersonSearching() throws Exception {
        search("zz_asha").andExpect(jsonPath("$", hasSize(0)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "%", "zz%", "zz_r__i"})
    void doesNotTreatBlanksOrSymbolsAsMatchingEveryone(String text) throws Exception {
        user("zz_ravi", "Ravi");

        search(text).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void sendsAtMostTwentyPeople() throws Exception {
        for (int i = 10; i < 31; i++) {
            user("zz_many" + i, "Person " + i);
        }

        search("zz_many").andExpect(jsonPath("$", hasSize(20)));
    }

    private ResultActions search(String text) throws Exception {
        return as(asha, get("/api/users").param("q", text));
    }
}
