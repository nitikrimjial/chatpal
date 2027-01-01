package com.chatpal.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.chatpal.FakeServices;
import com.chatpal.common.Theme;
import java.net.http.HttpHeaders;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

// The developer may have keys of their own in .env.
@TestPropertySource(properties = {"CHATPAL_GOOGLE_CLIENT_ID=", "CHATPAL_GOOGLE_CLIENT_SECRET=",
        "BREVO_API_KEY=", "MAIL_FROM="})
@Import(FakeServices.class)
class AccountPagesTest extends RealPagesTest {

    @Autowired
    private UserRepository users;
    @Autowired
    private FakeServices.Inbox inbox;

    /** Emails are limited per address, and the limit outlives a test. */
    private final String email = "pages." + UUID.randomUUID() + "@example.com";

    @AfterEach
    void removeUser() {
        users.findByUsername("pages_test").ifPresent(users::delete);
    }

    @Test
    void registersLogsOutAndLogsInThroughTheRealPages() throws Exception {
        String home = register("<script>alert(1)</script>");
        assertThat(home).contains("&lt;script&gt;alert(1)&lt;/script&gt;").doesNotContain("<script>alert(1)");

        String loggedOut = submit("/", "/logout");
        assertThat(loggedOut).contains("You&#039;re logged out").contains("name=\"password\"");

        String wrong = submit("/login", "username", "pages_test", "password", "nope nope");
        assertThat(wrong).contains("don&#039;t match").contains("value=\"pages_test\"").doesNotContain("nope nope");

        assertThat(submit("/login", "username", "pages_test", "password", "correct horse")).contains("Log out");
    }

    @Test
    void setsANewPasswordThroughTheRealPages() throws Exception {
        register("Pages");
        submit("/", "/logout");

        assertThat(submit("/forgot", "email", email)).contains(email).contains("name=\"code\"");
        String code = inbox.next().code();
        String refused = submit("/reset", "code", code, "password", "short");
        assertThat(refused).contains("at least 10 characters").contains("value=\"" + code + "\"").doesNotContain("value=\"short\"");

        assertThat(submit("/reset", "code", code, "password", "battery staple")).contains("Log out");
    }

    @Test
    void theAddEmailPageWorks() throws Exception {
        register("Pages");
        User old = users.findByUsername("pages_test").orElseThrow();
        old.setEmail(null);
        users.save(old);

        assertThat(submit("/add-email", "email", email, "password", "wrong one")).contains("isn&#039;t right");
        submit("/add-email", "email", email, "password", "correct horse");
        assertThat(submit("/verify", "code", inbox.next().code())).contains("Log out");
    }

    /** Otherwise the page would flash white before it turns dark. */
    @Test
    void theChosenLookIsInTheChatPageFromTheStart() throws Exception {
        assertThat(register("Pages")).contains("<html lang=\"en\" data-brightness=\"LIGHT\" data-theme=\"SKY\">");

        User user = users.findByUsername("pages_test").orElseThrow();
        user.setAppearance(new Appearance(Brightness.DEVICE, Theme.ROSE));
        users.save(user);

        assertThat(open("/")).contains("<html lang=\"en\" data-brightness=\"DEVICE\" data-theme=\"ROSE\">");
        assertThat(open("/privacy")).contains("<html lang=\"en\">");
    }

    @Test
    void offersGoogleOnlyWhereItIsSetUp() throws Exception {
        assertThat(browser.send(request("/login").build(), HttpResponse.BodyHandlers.ofString()).body())
                .contains("Forgot password?").doesNotContain("Google");
        assertThat(browser.send(request("/oauth2/authorization/google").build(), HttpResponse.BodyHandlers.ofString()).body())
                .contains("Forgot password?");
    }

    /** Google and new visitors have to be able to read it without an account. */
    @Test
    void everyoneCanReadThePrivacyPage() throws Exception {
        for (String page : new String[] {"/login", "/register"}) {
            assertThat(open(page)).contains("href=\"/privacy\"");
        }

        assertThat(open("/privacy")).contains("<h1>Privacy</h1>").contains("the person who runs this site").doesNotContain("mailto:");
    }

    @Test
    void keepsNoSessionOnTheServer() throws Exception {
        HttpResponse<String> login = browser.send(request("/login").build(), HttpResponse.BodyHandlers.ofString());

        assertThat(login.headers().allValues("Set-Cookie")).noneMatch(cookie -> cookie.startsWith("JSESSIONID"));
    }

    @Test
    void pagesCarryTheSecurityHeaders() throws Exception {
        HttpHeaders headers = browser.send(request("/login").build(), HttpResponse.BodyHandlers.discarding()).headers();

        assertThat(headers.firstValue("Content-Security-Policy")).hasValueSatisfying(
                policy -> assertThat(policy).contains("default-src 'self'"));
        assertThat(headers.firstValue("X-Frame-Options")).hasValue("DENY");
        assertThat(headers.firstValue("X-Content-Type-Options")).hasValue("nosniff");
        assertThat(headers.firstValue("Cache-Control")).hasValueSatisfying(
                caching -> assertThat(caching).contains("no-store"));
    }

    @Test
    void unknownAddressesShowChatPalsOwnErrorPage() throws Exception {
        register("Pages");

        HttpResponse<String> missing = browser.send(request("/nothing-here").build(), HttpResponse.BodyHandlers.ofString());

        assertThat(missing.statusCode()).isEqualTo(404);
        assertThat(missing.body()).contains("This page doesn't exist").doesNotContain("Whitelabel");
    }

    private String register(String name) throws Exception {
        inbox.reset();
        String codePage = submit("/register", "displayName", name, "email", email, "username", "pages_test",
                "password", "correct horse");
        assertThat(codePage).contains(email).contains("autocomplete=\"one-time-code\"");
        assertThat(submit("/verify", "code", "nonsense")).contains("isn&#039;t right");
        return submit("/verify", "code", inbox.next().code());
    }
}
