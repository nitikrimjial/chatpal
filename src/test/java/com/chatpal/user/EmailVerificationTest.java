package com.chatpal.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.FakeServices;
import com.chatpal.FakeServices.Email;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

class EmailVerificationTest extends AccountTest {


    @Test
    void theAccountExistsOnlyOnceTheCodeIsEntered() throws Exception {
        Cookie request = signUp();
        Email sent = inbox.next();

        assertThat(sent.to()).isEqualTo(email);
        assertThat(users.findByUsername("asha")).isEmpty();

        submit("/verify", request, "code", sent.code()).andExpect(redirectedUrl("/"))
                .andExpect(cookie().exists(LOGIN)).andExpect(cookie().maxAge(CODE, 0));
        assertThat(users.findByUsername("asha").orElseThrow().getEmail()).isEqualTo(email);
    }

    @Test
    void theCodePageSaysWhereTheCodeWent() throws Exception {
        send(get("/verify").cookie(signUp())).andExpect(status().isOk()).andExpect(model().attribute("email", email));
    }

    @Test
    void acceptsACodePastedWithSpaces() throws Exception {
        Cookie request = signUp();
        String code = inbox.next().code();

        submit("/verify", request, "code", " " + code.substring(0, 3) + " " + code.substring(3) + " ").andExpect(redirectedUrl("/"));
    }

    @Test
    void stopsAfterFiveWrongCodesEvenIfTheNextIsRight() throws Exception {
        Cookie request = signUp();
        String code = inbox.next().code();
        for (int i = 0; i < 5; i++) {
            submit("/verify", request, "code", wrong(code)).andExpect(status().is(422)).andExpect(cookie().doesNotExist(LOGIN));
        }

        submit("/verify", request, "code", code).andExpect(status().is(429)).andExpect(cookie().doesNotExist(LOGIN));
        assertThat(users.findByUsername("asha")).isEmpty();
    }

    @Test
    void aCodeStopsWorkingAfterTenMinutes() throws Exception {
        Cookie request = signUp();
        String code = inbox.next().code();
        minutesPass(11);

        ResultActions late = submit("/verify", request, "code", code).andExpect(status().is(422));

        assertThat(shown(late, "error")).asString().contains("expired");
    }

    @Test
    void aNewCodeReplacesTheOldOne() throws Exception {
        Cookie request = signUp();
        String first = inbox.next().code();
        minutesPass(2);

        submit("/verify/resend", request).andExpect(redirectedUrl("/verify?sent"));

        String second = inbox.next().code();
        if (!first.equals(second)) {
            submit("/verify", request, "code", first).andExpect(status().is(422));
        }
        submit("/verify", request, "code", second).andExpect(redirectedUrl("/"));
    }

    @Test
    void anotherCodeCannotBeRequestedStraightAway() throws Exception {
        Cookie request = signUp();
        inbox.next();

        submit("/verify/resend", request).andExpect(status().is(429));

        assertThat(inbox.staysEmpty()).isTrue();
    }

    @Test
    void aCodeWorksOnce() throws Exception {
        Cookie request = signUp();
        String code = inbox.next().code();
        submit("/verify", request, "code", code);

        submit("/verify", request, "code", code).andExpect(redirectedUrl("/register")).andExpect(cookie().doesNotExist(LOGIN));
    }

    @Test
    void aCodeIsUselessInAnotherBrowser() throws Exception {
        signUp();
        String code = inbox.next().code();

        submit("/verify", null, "code", code).andExpect(redirectedUrl("/register"));
        submit("/verify", new Cookie(CODE, "guess"), "code", code).andExpect(redirectedUrl("/register"));
    }

    @Test
    void theDatabaseNeverHoldsTheCodeOrThePassword() throws Exception {
        signUp();
        String code = inbox.next().code();

        String row = jdbc.queryForMap("select code_hash, password_hash, username from email_codes where email = ?", email).toString();

        assertThat(row).doesNotContain(code).doesNotContain(PASSWORD);
    }

    /** The page must look the same as for a new address. Only the owner learns of the account, by email. */
    @Test
    void doesNotRevealThatAnAddressAlreadyHasAnAccount() throws Exception {
        submit("/verify", signUp(), "code", inbox.next().code());

        ResultActions again = signUp("Someone", email, "someone", PASSWORD).andExpect(redirectedUrl("/verify"));

        Email sent = inbox.next();
        assertThat(sent.to()).isEqualTo(email);
        assertThat(sent.hasCode()).isFalse();
        assertThat(sent.html()).contains("already have");
        assertThat(cookieFrom(again, CODE)).isNotNull();
    }

    @Test
    void someoneElseMayTakeTheUsernameInTheMeantime() throws Exception {
        Cookie request = signUp();
        String code = inbox.next().code();
        users.save(new User("asha", "Faster Asha", "hash"));

        submit("/verify", request, "code", code).andExpect(status().is(422))
                .andExpect(model().attributeHasFieldErrorCode("form", "username", "taken")).andExpect(cookie().doesNotExist(LOGIN));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "asha", "asha@example", "asha@" + FakeServices.UNKNOWN_DOMAIN})
    void needsARealEmailAddress(String email) throws Exception {
        signUp("Asha K", email, "asha", PASSWORD).andExpect(status().is(422))
                .andExpect(model().attributeHasFieldErrors("form", "email")).andExpect(cookie().doesNotExist(CODE));

        assertThat(inbox.staysEmpty()).isTrue();
    }

    @Test
    void saysSoWhenTheEmailCannotBeSent() throws Exception {
        inbox.breakDown();

        signUp("Asha K", email, "asha", PASSWORD).andExpect(status().is(503)).andExpect(model().attributeExists("error"))
                .andExpect(cookie().doesNotExist(CODE));

        assertThat(jdbc.queryForObject("select count(*) from email_codes where email = ?", Integer.class, email)).isZero();
    }

    @Test
    void doesNotFloodAnInbox() throws Exception {
        String victim = "victim." + email;
        for (int i = 0; i < 5; i++) {
            signUp("Asha K", victim, "asha" + i, PASSWORD).andExpect(redirectedUrl("/verify"));
        }

        signUp("Asha K", victim, "asha6", PASSWORD).andExpect(status().is(429)).andExpect(cookie().doesNotExist(CODE));
    }

    @Test
    void forgetsSignUpsThatWereNeverFinished() throws Exception {
        signUp();
        minutesPass(61);

        signUp("Ravi", "ravi@example.com", "ravi", PASSWORD);

        assertThat(jdbc.queryForObject("select count(*) from email_codes where email = ?", Integer.class, email)).isZero();
    }

    @Test
    void tellsWhetherAUsernameIsFree() throws Exception {
        users.save(new User("taken_name", "Someone", "hash"));

        assertThat(problemWith("taken_name")).contains("taken");
        assertThat(problemWith("TAKEN_name")).contains("taken");
        assertThat(problemWith("ab")).contains("3 to 30");
        assertThat(problemWith("free_name")).isEmpty();
    }

    private String problemWith(String username) throws Exception {
        return send(get("/register/username").param("name", username)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private Cookie signUp() throws Exception {
        ResultActions form = signUp("Asha K", " " + email.toUpperCase(), "asha", PASSWORD).andExpect(redirectedUrl("/verify"))
                .andExpect(cookie().doesNotExist(LOGIN)).andExpect(cookie().httpOnly(CODE, true));
        return cookieFrom(form, CODE);
    }
}
