package com.chatpal.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.ApiTest;
import com.chatpal.user.User;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/** Page scripts need a status they can act on. A redirect would hand them the login page instead. */
class ApiSecurityTest extends ApiTest {

    @Autowired
    private JwtService tokens;

    @Test
    void visitorsAreToldToLogIn() throws Exception {
        mvc.perform(get("/api/conversations"))
                .andExpect(status().isUnauthorized()).andExpect(header().doesNotExist("Location"));
    }

    @Test
    void requestsWithoutACsrfTokenAreRefused() throws Exception {
        User asha = user("asha", "Asha");
        Cookie login = new Cookie("chatpal_token", tokens.issue(new CurrentUser(asha.getId(), "asha"), 0));

        mvc.perform(post("/api/conversations/group").cookie(login)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Location"));
    }

    @Test
    void hugeRequestsAreNotReadToTheEnd() throws Exception {
        as(user("asha", "Asha"), post("/api/conversations/group"), "{\"name\": \"" + "x".repeat(100_000) + "\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value("Failed to read request"));
    }
}
