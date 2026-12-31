package com.chatpal.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AccountFlowTest {

    private static final String COOKIE = "chatpal_token";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;

    @Test
    void visitorsAreSentToTheLoginPage() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }

    @Test
    void registeringLogsTheUserIn() throws Exception {
        Cookie token = register("Asha K", "asha", "correct horse").andExpect(redirectedUrl("/"))
                .andExpect(cookie().httpOnly(COOKIE, true))
                .andExpect(cookie().attribute(COOKIE, "SameSite", "Lax"))
                .andExpect(cookie().maxAge(COOKIE, 12 * 60 * 60))
                .andReturn().getResponse().getCookie(COOKIE);

        mvc.perform(get("/").cookie(token)).andExpect(status().isOk()).andExpect(model().attribute("displayName", "Asha K"));
    }

    @Test
    void neverStoresThePasswordItself() throws Exception {
        register("Asha K", "asha", "correct horse");

        assertThat(users.findByUsername("asha").orElseThrow().getPasswordHash())
                .startsWith("$2").doesNotContain("correct horse");
    }

    @Test
    void aUsernameCanOnlyBeTakenOnceInAnyCase() throws Exception {
        register("Asha K", "asha", "correct horse");

        register("Someone Else", "ASHA", "another password")
                .andExpect(status().is(422))
                .andExpect(model().attributeHasFieldErrorCode("form", "username", "taken"))
                .andExpect(cookie().doesNotExist(COOKIE));
    }

    @ParameterizedTest
    @CsvSource({
            "'   ',     asha,       correct horse, displayName",
            "Asha,      ab,         correct horse, username",
            "Asha,      has space,  correct horse, username",
            "Asha,      <b>asha,    correct horse, username",
            "Asha,      asha,       7letter,       password",
    })
    void explainsWhichDetailIsWrong(String name, String username, String password, String wrongField) throws Exception {
        register(name, username, password)
                .andExpect(status().is(422))
                .andExpect(model().attributeHasFieldErrors("form", wrongField))
                .andExpect(cookie().doesNotExist(COOKIE));
        assertThat(users.findByUsername(username)).isEmpty();
    }

    @Test
    void rejectsPasswordsTooLongToBeHashedInFull() throws Exception {
        register("Asha", "asha", "प".repeat(25)).andExpect(status().is(422))
                .andExpect(model().attributeHasFieldErrors("form", "password"));
    }

    @Test
    void logsInWithTheRightPassword() throws Exception {
        register("Asha K", "asha", "correct horse");

        Cookie token = login("Asha ", "correct horse").andExpect(redirectedUrl("/")).andReturn().getResponse().getCookie(COOKIE);

        mvc.perform(get("/").cookie(token)).andExpect(status().isOk());
    }

    @Test
    void doesNotRevealWhetherAUsernameExists() throws Exception {
        register("Asha K", "asha", "correct horse");

        Object wrongPassword = login("asha", "wrong").andExpect(status().isUnauthorized())
                .andExpect(cookie().doesNotExist(COOKIE)).andReturn().getModelAndView().getModel().get("error");
        Object unknownUser = login("nobody_here", "wrong").andExpect(status().isUnauthorized())
                .andReturn().getModelAndView().getModel().get("error");

        assertThat(wrongPassword).isNotNull().isEqualTo(unknownUser);
    }

    @Test
    void stopsGuessingEvenIfTheNextGuessIsRight() throws Exception {
        register("Asha K", "guessed", "correct horse");
        for (int i = 0; i < 5; i++) {
            mvc.perform(loginFrom("10.0.0.5", "guessed", "wrong")).andExpect(status().isUnauthorized());
        }

        mvc.perform(loginFrom("10.0.0.5", "guessed", "correct horse"))
                .andExpect(status().isTooManyRequests()).andExpect(cookie().doesNotExist(COOKIE));
    }

    /** The database ignores accents, so other spellings would otherwise be counted as other usernames. */
    @Test
    void onlyTheExactUsernameLogsIn() throws Exception {
        register("Asha K", "spelled", "correct horse");

        login("sp\u00e9lled", "correct horse").andExpect(status().isUnauthorized());
        login("x".repeat(5000), "correct horse").andExpect(status().isUnauthorized());
    }

    @Test
    void aFakeTokenIsNotAccepted() throws Exception {
        mvc.perform(get("/").cookie(new Cookie(COOKIE, "made.up.token"))).andExpect(redirectedUrl("/login"));
    }

    @Test
    void loggedInUsersSkipTheLoginAndRegisterPages() throws Exception {
        Cookie token = register("Asha K", "asha", "correct horse").andReturn().getResponse().getCookie(COOKIE);

        mvc.perform(get("/login").cookie(token)).andExpect(redirectedUrl("/"));
        mvc.perform(get("/register").cookie(token)).andExpect(redirectedUrl("/"));
    }

    @Test
    void loggingOutRemovesTheToken() throws Exception {
        Cookie token = register("Asha K", "asha", "correct horse").andReturn().getResponse().getCookie(COOKIE);

        mvc.perform(post("/logout").cookie(token).with(csrf()))
                .andExpect(redirectedUrl("/login?loggedout")).andExpect(cookie().maxAge(COOKIE, 0));
    }

    @Test
    void anotherWebsiteCannotLogTheUserOut() throws Exception {
        Cookie token = register("Asha K", "asha", "correct horse").andReturn().getResponse().getCookie(COOKIE);

        mvc.perform(post("/logout").cookie(token)).andExpect(cookie().doesNotExist(COOKIE));
    }

    @Test
    void anExpiredFormExplainsWhatHappened() throws Exception {
        mvc.perform(post("/login").param("username", "asha").param("password", "x")).andExpect(redirectedUrl("/login?expired"));
    }

    private ResultActions register(String name, String username, String password) throws Exception {
        return mvc.perform(post("/register").with(csrf())
                .param("displayName", name).param("username", username).param("password", password));
    }

    private ResultActions login(String username, String password) throws Exception {
        return mvc.perform(loginFrom("127.0.0.1", username, password));
    }

    private MockHttpServletRequestBuilder loginFrom(String address, String username, String password) {
        return post("/login").with(csrf()).param("username", username).param("password", password)
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                });
    }
}
