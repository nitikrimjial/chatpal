package com.chatpal.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.ApiTest;
import com.chatpal.common.Theme;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class AppearanceTest extends ApiTest {

    private static final Appearance TODAYS_LOOK = new Appearance(Brightness.LIGHT, Theme.SKY);

    @Autowired
    private JdbcTemplate jdbc;

    private User asha;
    private User ravi;

    @BeforeEach
    void createPeople() {
        asha = user("look_asha", "Asha K");
        ravi = user("look_ravi", "Ravi S");
    }

    @Test
    void everyoneStartsWithTodaysLook() throws Exception {
        showsIn(asha, TODAYS_LOOK);
    }

    @Test
    void aChoiceIsKeptForThatPersonOnly() throws Exception {
        choose(asha, "{\"brightness\": \"DARK\", \"theme\": \"ROSE\"}", 204);
        showsIn(asha, new Appearance(Brightness.DARK, Theme.ROSE));
        showsIn(ravi, TODAYS_LOOK);

        choose(asha, "{\"brightness\": \"DEVICE\", \"theme\": \"ROSE\"}", 204);
        showsIn(asha, new Appearance(Brightness.DEVICE, Theme.ROSE));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"brightness\": \"DARK\", \"theme\": \"PLAID\"}",
            "{\"brightness\": \"DIM\", \"theme\": \"ROSE\"}",
            "{\"brightness\": \"DARK\"}",
            "{\"theme\": \"ROSE\"}",
            "{}"})
    void onlyKnownNamesAreAccepted(String choice) throws Exception {
        choose(asha, choice, 400);
        showsIn(asha, TODAYS_LOOK);
    }

    /** A theme may be taken out of ChatPal while someone still has it. */
    @Test
    void aNameThatNoLongerExistsCountsAsNoChoice() throws Exception {
        entityManager.flush();
        jdbc.update("update users set theme = 'PLAID', brightness = 'DIM' where id = ?", asha.getId());
        entityManager.clear();

        showsIn(asha, TODAYS_LOOK);
    }

    private void choose(User user, String choice, int answer) throws Exception {
        as(user, put("/api/me/appearance"), choice).andExpect(status().is(answer));
    }

    private void showsIn(User user, Appearance appearance) throws Exception {
        entityManager.flush();
        entityManager.clear();
        as(user, get("/")).andExpect(status().isOk()).andExpect(model().attribute("appearance", appearance));
    }
}
