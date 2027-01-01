package com.chatpal.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.FakeServices;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;

class PasswordResetTest extends AccountTest {

    private static final String NEW_PASSWORD = "battery staple";

    @Autowired
    private PasswordEncoder passwords;

    @BeforeEach
    void createAccount() {
        User asha = new User("asha", "Asha K", passwords.encode(PASSWORD));
        asha.setEmail(email);
        users.save(asha);
    }

    @Test
    void theEmailedCodeSetsANewPassword() throws Exception {
        Cookie request = forgot(email);

        submit("/reset", request, "code", inbox.next().code(), "password", NEW_PASSWORD).andExpect(redirectedUrl("/"))
                .andExpect(cookie().exists(LOGIN)).andExpect(cookie().maxAge(CODE, 0));

        login("asha", PASSWORD).andExpect(status().isUnauthorized());
        login("asha", NEW_PASSWORD).andExpect(redirectedUrl("/"));
    }

    @Test
    void endsEveryEarlierLogin() throws Exception {
        Cookie stolen = cookieFrom(login("asha", PASSWORD), LOGIN);
        send(get("/").cookie(stolen)).andExpect(status().isOk());

        Cookie request = forgot(email);
        Cookie fresh = cookieFrom(submit("/reset", request, "code", inbox.next().code(), "password", NEW_PASSWORD), LOGIN);

        send(get("/").cookie(stolen)).andExpect(redirectedUrl("/login"));
        send(get("/").cookie(fresh)).andExpect(status().isOk());
    }

    @Test
    void tellsTheOwnerThatThePasswordChanged() throws Exception {
        Cookie request = forgot(email);
        submit("/reset", request, "code", inbox.next().code(), "password", NEW_PASSWORD);

        assertThat(inbox.next()).satisfies(notice -> {
            assertThat(notice.to()).isEqualTo(email);
            assertThat(notice.subject()).contains("password was changed");
        });
    }

    /** The pages must behave the same whether or not the address has an account. */
    @Test
    void doesNotRevealWhoHasAnAccount() throws Exception {
        Cookie unknown = forgot("nobody@example.com");
        assertThat(inbox.staysEmpty()).isTrue();
        Cookie known = forgot(email);
        String code = inbox.next().code();

        Object forKnown = shown(submit("/reset", known, "code", wrong(code), "password", NEW_PASSWORD)
                .andExpect(status().is(422)), "error");
        Object forUnknown = shown(submit("/reset", unknown, "code", "123456", "password", NEW_PASSWORD)
                .andExpect(status().is(422)), "error");

        assertThat(forKnown).isNotNull().isEqualTo(forUnknown);
    }

    @Test
    void doesNotRevealAProblemWithSending() throws Exception {
        inbox.breakDown();

        forgot(email);
    }

    @Test
    void aWeakPasswordDoesNotUseUpTheCode() throws Exception {
        Cookie request = forgot(email);
        String code = inbox.next().code();

        for (String weak : new String[] {"short", FakeServices.LEAKED_PASSWORD}) {
            ResultActions refused = submit("/reset", request, "code", code, "password", weak).andExpect(status().is(422));
            assertThat(shown(refused, "passwordError")).isNotNull();
        }

        submit("/reset", request, "code", code, "password", NEW_PASSWORD).andExpect(redirectedUrl("/"));
    }

    @Test
    void guessingTheCodeChangesNothing() throws Exception {
        Cookie request = forgot(email);
        String code = inbox.next().code();
        for (int i = 0; i < 5; i++) {
            submit("/reset", request, "code", wrong(code), "password", NEW_PASSWORD).andExpect(status().is(422));
        }

        submit("/reset", request, "code", code, "password", NEW_PASSWORD).andExpect(status().is(429));
        login("asha", PASSWORD).andExpect(redirectedUrl("/"));
    }

    @Test
    void aResetCodeOnlyWorksOnItsOwnPage() throws Exception {
        Cookie request = forgot(email);

        submit("/verify", request, "code", inbox.next().code()).andExpect(redirectedUrl("/register"))
                .andExpect(cookie().doesNotExist(LOGIN));
    }

    @Test
    void aSignUpCodeCannotChangeAPassword() throws Exception {
        Cookie request = cookieFrom(signUp("Ravi", "ravi@example.com", "ravi", PASSWORD), CODE);

        submit("/reset", request, "code", inbox.next().code(), "password", NEW_PASSWORD).andExpect(redirectedUrl("/forgot"));
    }

    @Test
    void asksForAValidAddress() throws Exception {
        submit("/forgot", null, "email", "asha").andExpect(status().is(422)).andExpect(cookie().doesNotExist(CODE));
    }

    @Test
    void sendsANewCodeOnRequest() throws Exception {
        Cookie request = forgot(email);
        inbox.next();
        minutesPass(2);

        submit("/reset/resend", request).andExpect(redirectedUrl("/reset?sent"));

        submit("/reset", request, "code", inbox.next().code(), "password", NEW_PASSWORD).andExpect(redirectedUrl("/"));
    }

    private Cookie forgot(String email) throws Exception {
        return cookieFrom(submit("/forgot", null, "email", email).andExpect(redirectedUrl("/reset")), CODE);
    }
}
