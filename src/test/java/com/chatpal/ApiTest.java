package com.chatpal;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.chatpal.security.CurrentUser;
import com.chatpal.user.User;
import com.chatpal.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Calls the JSON API as different users. Everything a test saves is rolled back afterwards. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public abstract class ApiTest {

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected UserRepository users;
    @Autowired
    protected EntityManager entityManager;

    protected User user(String username, String displayName) {
        return users.save(new User(username, displayName, "hash"));
    }

    protected ResultActions as(User user, MockHttpServletRequestBuilder request) throws Exception {
        // Start and end with nothing in memory, so every request reads what the database really holds.
        entityManager.flush();
        entityManager.clear();
        ResultActions result = mvc.perform(signedIn(user, request));
        entityManager.flush();
        entityManager.clear();
        return result;
    }

    protected ResultActions as(User user, MockHttpServletRequestBuilder request, String json) throws Exception {
        return as(user, request.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    public static MockHttpServletRequestBuilder signedIn(User user, MockHttpServletRequestBuilder request) {
        return request.with(csrf()).with(authentication(UsernamePasswordAuthenticationToken.authenticated(
                new CurrentUser(user.getId(), user.getUsername()), null, AuthorityUtils.NO_AUTHORITIES)));
    }

    public static long idIn(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
