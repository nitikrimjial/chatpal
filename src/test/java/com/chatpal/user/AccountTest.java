package com.chatpal.user;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.chatpal.FakeServices;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Uses the account pages like a browser would. Everything a test saves is rolled back afterwards. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(FakeServices.class)
@Transactional
abstract class AccountTest {

    protected static final String LOGIN = "chatpal_token";
    protected static final String CODE = "chatpal_code";
    protected static final String PASSWORD = "correct horse";

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected UserRepository users;
    @Autowired
    protected FakeServices.Inbox inbox;
    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected EntityManager entityManager;

    /** Limits are kept per address and outlive a test, so each test uses its own. */
    protected final String address = "10." + ThreadLocalRandom.current().nextInt(256) + "."
            + ThreadLocalRandom.current().nextInt(256) + "." + ThreadLocalRandom.current().nextInt(256);

    protected final String email = "asha." + address + "@example.com";

    @BeforeEach
    void emptyInbox() {
        inbox.reset();
    }

    /** Fills in the sign-up form, and the emailed code too if the form was accepted. */
    protected ResultActions register(String name, String username, String password) throws Exception {
        String email = username.toLowerCase().replaceAll("[^a-z0-9]", "") + "." + address + "@example.com";
        ResultActions form = signUp(name, email, username, password);
        Cookie request = cookieFrom(form, CODE);
        return request == null ? form : submit("/verify", request, "code", inbox.next().code());
    }

    protected ResultActions signUp(String name, String email, String username, String password) throws Exception {
        return submit("/register", null, "displayName", name, "email", email, "username", username, "password", password);
    }

    protected ResultActions login(String username, String password) throws Exception {
        return submit("/login", null, "username", username, "password", password);
    }

    protected ResultActions submit(String page, Cookie cookie, String... namesAndValues) throws Exception {
        MockHttpServletRequestBuilder request = post(page).with(csrf()).with(sender -> {
            sender.setRemoteAddr(address);
            return sender;
        });
        if (cookie != null) {
            request.cookie(cookie);
        }
        for (int i = 0; i < namesAndValues.length; i += 2) {
            request.param(namesAndValues[i], namesAndValues[i + 1]);
        }
        return send(request);
    }

    /** Starts and ends with nothing in memory, so every request reads what the database really holds. */
    protected ResultActions send(MockHttpServletRequestBuilder request) throws Exception {
        entityManager.flush();
        entityManager.clear();
        ResultActions result = mvc.perform(request);
        entityManager.flush();
        entityManager.clear();
        return result;
    }

    protected static Cookie cookieFrom(ResultActions result, String name) {
        return result.andReturn().getResponse().getCookie(name);
    }

    protected static Object shown(ResultActions result, String name) {
        return result.andReturn().getModelAndView().getModel().get(name);
    }

    /** As if this much time had passed since the last code was sent. */
    protected void minutesPass(int minutes) {
        jdbc.update("update email_codes set sent_at = date_sub(sent_at, interval ? minute), "
                + "created_at = date_sub(created_at, interval ? minute)", minutes, minutes);
    }

    protected static String wrong(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }
}
