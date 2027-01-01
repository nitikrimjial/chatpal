package com.chatpal.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.FakeGoogle;
import com.nimbusds.jwt.JWTClaimsSet;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

@Import(FakeGoogle.class)
class GoogleLoginTest extends AccountTest {

    private static final String REQUEST = "chatpal_google_request";
    private static final String SIGN_UP = "chatpal_google_signup";
    private static final String ID = "110169484474386276334";

    @Autowired
    private FakeGoogle.Server google;
    @Autowired
    private PasswordEncoder passwords;

    private String gmail;
    private Map<String, String> asked;
    private Cookie request;

    @BeforeEach
    void goToGoogle() throws Exception {
        gmail = "asha." + UUID.randomUUID() + "@gmail.com";
        ResultActions start = send(get("/oauth2/authorization/google")).andExpect(status().is3xxRedirection());
        asked = UriComponentsBuilder.fromUriString(start.andReturn().getResponse().getRedirectedUrl()).build()
                .getQueryParams().toSingleValueMap();
        asked.replaceAll((name, value) -> UriUtils.decode(value, StandardCharsets.UTF_8));
        request = cookieFrom(start, REQUEST);
    }

    @Test
    void asksGoogleOnlyForWhatIsNeeded() {
        assertThat(asked.get("scope").split(" ")).containsExactlyInAnyOrder("openid", "profile", "email");
        assertThat(asked).containsEntry("client_id", FakeGoogle.CLIENT_ID).containsEntry("response_type", "code")
                .containsEntry("prompt", "select_account")
                .containsEntry("redirect_uri", "http://localhost/login/oauth2/code/google");
        assertThat(request.isHttpOnly()).isTrue();
    }

    /** A code that someone intercepts is worthless without the secret that stays between this browser and ChatPal. */
    @Test
    void provesThatTheSameBrowserStartedTheLogin() throws Exception {
        comeBack(person());

        String verifier = UriComponentsBuilder.fromUriString("?" + google.tokenRequest()).build().getQueryParams().getFirst("code_verifier");
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
        assertThat(asked).containsEntry("code_challenge_method", "S256")
                .containsEntry("code_challenge", Base64.getUrlEncoder().withoutPadding().encodeToString(hash));
    }

    @Test
    void someoneNewChoosesAUsernameFirst() throws Exception {
        Cookie signUp = cookieFrom(comeBack(person()).andExpect(redirectedUrl("/register/google"))
                .andExpect(cookie().doesNotExist(LOGIN)).andExpect(cookie().maxAge(REQUEST, 0)), SIGN_UP);
        assertThat(users.findByEmail(gmail)).isEmpty();
        send(get("/register/google").cookie(signUp)).andExpect(status().isOk()).andExpect(model().attribute("email", gmail));

        Cookie login = cookieFrom(finish(signUp, "Asha K", "asha_new").andExpect(redirectedUrl("/")), LOGIN);

        send(get("/").cookie(login)).andExpect(status().isOk()).andExpect(model().attribute("displayName", "Asha K"));
        assertThat(users.findByUsername("asha_new").orElseThrow()).satisfies(asha -> {
            assertThat(asha.getEmail()).isEqualTo(gmail);
            assertThat(asha.getPasswordHash()).isNull();
        });
    }

    @Test
    void comesStraightInTheNextTimeEvenWithANewAddress() throws Exception {
        finish(cookieFrom(comeBack(person()), SIGN_UP), "Asha K", "asha_new");

        goToGoogle();
        comeBack(person().claim("email", "asha.changed@gmail.com")).andExpect(redirectedUrl("/")).andExpect(cookie().exists(LOGIN));
    }

    @Test
    void joinsAnExistingAccountWithTheSameAddress() throws Exception {
        existingAccount(gmail);

        comeBack(person()).andExpect(redirectedUrl("/")).andExpect(cookie().exists(LOGIN));

        assertThat(users.findByUsername("asha").orElseThrow().getGoogleId()).isEqualTo(ID);
        login("asha", PASSWORD).andExpect(redirectedUrl("/"));
    }

    @Test
    void joinsAnAccountWithACompanyAddressRunByGoogle() throws Exception {
        existingAccount(email);

        comeBack(person().claim("email", email).claim("hd", "example.com")).andExpect(redirectedUrl("/"));
    }

    /** Google only checked such an address once, maybe years ago. It may belong to someone else by now. */
    @Test
    void doesNotJoinAnAccountWhoseAddressGoogleCannotVouchFor() throws Exception {
        existingAccount(email);

        comeBack(person().claim("email", email)).andExpect(redirectedUrl("/login?google=password"))
                .andExpect(cookie().doesNotExist(LOGIN));

        assertThat(users.findByUsername("asha").orElseThrow().getGoogleId()).isNull();
    }

    @Test
    void anAccountStaysWithTheFirstGoogleAccount() throws Exception {
        existingAccount(gmail);
        comeBack(person());

        goToGoogle();
        gmail = users.findByUsername("asha").orElseThrow().getEmail();
        comeBack(person().subject("999")).andExpect(redirectedUrl("/login?google=password")).andExpect(cookie().doesNotExist(LOGIN));
    }

    @Test
    void refusesAnAddressThatWasNeverChecked() throws Exception {
        existingAccount(gmail);

        comeBack(person().claim("email_verified", false)).andExpect(redirectedUrl("/login?google=failed"))
                .andExpect(cookie().doesNotExist(LOGIN));
    }

    @Test
    void refusesAnswersNotSignedByGoogle() throws Exception {
        existingAccount(gmail);
        google.willBeImpersonatedSaying(person().build());

        refused(open(asked.get("state"), request));
    }

    @ParameterizedTest
    @CsvSource({"iss, https://evil.example", "aud, another-app", "nonce, from-another-login"})
    void refusesAnswersMeantForSomethingElse(String claim, String value) throws Exception {
        existingAccount(gmail);

        refused(comeBack(person().claim(claim, value)));
    }

    @Test
    void refusesOldAnswers() throws Exception {
        existingAccount(gmail);
        Instant yesterday = Instant.now().minusSeconds(86400);

        refused(comeBack(person().issueTime(Date.from(yesterday)).expirationTime(Date.from(yesterday.plusSeconds(3600)))));
    }

    /** Otherwise a link could log someone in to a stranger's account without them noticing. */
    @Test
    void refusesALoginThatAnotherBrowserStarted() throws Exception {
        existingAccount(gmail);
        google.willSay(person().build());

        refused(open(asked.get("state"), null));
        refused(open("made-up", request));
        refused(open(asked.get("state"), new Cookie(REQUEST, "nonsense")));
    }

    @Test
    void returnsToTheLoginPageWhenCancelled() throws Exception {
        send(get("/login/oauth2/code/google").param("error", "access_denied").param("state", asked.get("state")).cookie(request))
                .andExpect(redirectedUrl("/login?google=cancelled"));
    }

    @Test
    void theUsernamePageNeedsGoogleFirst() throws Exception {
        send(get("/register/google")).andExpect(redirectedUrl("/login"));
        finish(new Cookie(SIGN_UP, "guess"), "Asha K", "asha_new").andExpect(redirectedUrl("/login"));

        assertThat(users.findByUsername("asha_new")).isEmpty();
    }

    @Test
    void explainsAProblemWithTheUsername() throws Exception {
        existingAccount(email);
        Cookie signUp = cookieFrom(comeBack(person()), SIGN_UP);

        finish(signUp, "Asha K", "asha").andExpect(status().is(422)).andExpect(model().attributeHasFieldErrorCode("form", "username", "taken"));
        finish(signUp, " ", "a b").andExpect(status().is(422)).andExpect(model().attributeHasFieldErrors("form", "username", "displayName"));
        finish(signUp, "Asha K", "asha_new").andExpect(redirectedUrl("/"));
    }

    @Test
    void aSignUpCanBeFinishedOnce() throws Exception {
        Cookie signUp = cookieFrom(comeBack(person()), SIGN_UP);
        finish(signUp, "Asha K", "asha_new");

        finish(signUp, "Asha K", "asha_second").andExpect(redirectedUrl("/login"));

        assertThat(users.findByUsername("asha_second")).isEmpty();
    }

    /** The last one is the text that stands in for a missing password when timing is hidden. */
    @ParameterizedTest
    @CsvSource({"''", "null", "no user has this password"})
    void noPasswordOpensAnAccountWithoutOne(String password) throws Exception {
        finish(cookieFrom(comeBack(person()), SIGN_UP), "Asha K", "asha_new");

        login("asha_new", password).andExpect(status().isUnauthorized()).andExpect(cookie().doesNotExist(LOGIN));
    }

    @Test
    void aPasswordCanBeSetLater() throws Exception {
        finish(cookieFrom(comeBack(person()), SIGN_UP), "Asha K", "asha_new");

        Cookie forgot = cookieFrom(submit("/forgot", null, "email", gmail), CODE);
        submit("/reset", forgot, "code", inbox.next().code(), "password", PASSWORD).andExpect(redirectedUrl("/"));

        login("asha_new", PASSWORD).andExpect(redirectedUrl("/"));
    }

    private void existingAccount(String address) {
        User asha = new User("asha", "Asha K", passwords.encode(PASSWORD));
        asha.setEmail(address);
        users.save(asha);
    }

    private JWTClaimsSet.Builder person() {
        return FakeGoogle.Server.person(ID, gmail, "Asha Kumar", asked.get("nonce"));
    }

    private ResultActions comeBack(JWTClaimsSet.Builder claims) throws Exception {
        google.willSay(claims.build());
        return open(asked.get("state"), request);
    }

    private ResultActions open(String state, Cookie started) throws Exception {
        var back = get("/login/oauth2/code/google").param("code", "one-time-code").param("state", state);
        return send(started == null ? back : back.cookie(started));
    }

    private static void refused(ResultActions result) throws Exception {
        result.andExpect(redirectedUrl("/login?google=failed")).andExpect(cookie().doesNotExist(LOGIN))
                .andExpect(cookie().doesNotExist(SIGN_UP));
    }

    private ResultActions finish(Cookie signUp, String name, String username) throws Exception {
        return submit("/register/google", signUp, "displayName", name, "username", username);
    }
}
