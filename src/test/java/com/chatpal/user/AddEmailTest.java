package com.chatpal.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Accounts from before ChatPal asked for an email. */
class AddEmailTest extends AccountTest {


    @Autowired
    private PasswordEncoder passwords;

    private Cookie asha;

    @BeforeEach
    void logInToAnOldAccount() throws Exception {
        users.save(new User("asha", "Asha K", passwords.encode(PASSWORD)));
        asha = cookieFrom(login("asha", PASSWORD).andExpect(redirectedUrl("/add-email")), LOGIN);
    }

    @Test
    void addsTheAddressOnceTheCodeIsEntered() throws Exception {
        Cookie request = add(email);
        assertThat(users.findByUsername("asha").orElseThrow().getEmail()).isNull();

        sendCode(asha, request, inbox.next().code()).andExpect(redirectedUrl("/"));

        assertThat(users.findByUsername("asha").orElseThrow().getEmail()).isEqualTo(email);
        login(email, PASSWORD).andExpect(redirectedUrl("/"));
    }

    @Test
    void canBeSkipped() throws Exception {
        send(get("/").cookie(asha)).andExpect(status().isOk());
    }

    /** Otherwise a stolen login would be enough to take over the account for good. */
    @Test
    void needsThePassword() throws Exception {
        submit("/add-email", asha, "email", email, "password", "not the password").andExpect(status().is(422));

        assertThat(inbox.staysEmpty()).isTrue();
    }

    @Test
    void someoneElsesCodeDoesNotCount() throws Exception {
        Cookie request = add(email);
        String code = inbox.next().code();
        users.save(new User("ravi", "Ravi", passwords.encode(PASSWORD)));
        Cookie ravi = cookieFrom(login("ravi", PASSWORD), LOGIN);

        sendCode(ravi, request, code).andExpect(redirectedUrl("/register"));

        assertThat(users.findByUsername("ravi").orElseThrow().getEmail()).isNull();
    }

    @Test
    void anAddressBelongsToOneAccount() throws Exception {
        User ravi = new User("ravi", "Ravi", "hash");
        ravi.setEmail(email);
        users.save(ravi);

        add(email);

        assertThat(inbox.next().hasCode()).isFalse();
    }

    @Test
    void anAddressThatIsSetCannotBeReplacedThisWay() throws Exception {
        Cookie request = add(email);
        sendCode(asha, request, inbox.next().code());

        submit("/add-email", asha, "email", "other@example.com", "password", PASSWORD).andExpect(redirectedUrl("/"));
        send(get("/add-email").cookie(asha)).andExpect(redirectedUrl("/"));
    }

    private Cookie add(String email) throws Exception {
        return cookieFrom(submit("/add-email", asha, "email", email, "password", PASSWORD).andExpect(redirectedUrl("/verify")), CODE);
    }

    private ResultActions sendCode(Cookie login, Cookie request, String code) throws Exception {
        MockHttpServletRequestBuilder verify = post("/verify").with(csrf())
                .cookie(login, request).param("code", code);
        return send(verify);
    }
}
