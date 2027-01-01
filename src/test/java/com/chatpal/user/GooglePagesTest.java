package com.chatpal.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.chatpal.FakeGoogle;
import com.chatpal.FakeServices;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@Import({FakeServices.class, FakeGoogle.class})
class GooglePagesTest extends RealPagesTest {

    private static final String BUTTON = "/oauth2/authorization/google";

    @Autowired
    private FakeGoogle.Server google;
    @Autowired
    private UserRepository users;

    @AfterEach
    void removeUser() {
        users.findByUsername("pages_google").ifPresent(users::delete);
    }

    @Test
    void signsUpAndComesBackThroughTheRealPages() throws Exception {
        String email = "asha." + UUID.randomUUID() + "@gmail.com";
        google.isUsedBy(email, "<b>Asha</b>");
        assertThat(open("/login")).contains("Continue with Google").contains("href=\"" + BUTTON + "\"");
        assertThat(open("/register")).contains("Continue with Google");

        assertThat(open(BUTTON)).contains("Choose your username").contains(email)
                .contains("value=\"&lt;b&gt;Asha&lt;/b&gt;\"").doesNotContain("<b>Asha");
        assertThat(submit("/register/google", "displayName", "Asha", "username", "a b")).contains("field-problem").contains(email);
        assertThat(submit("/register/google", "displayName", "Asha", "username", "pages_google")).contains("Log out");

        submit("/", "/logout");
        assertThat(open(BUTTON)).contains("Log out");
    }

    @Test
    void explainsWhatWentWrong() throws Exception {
        assertThat(open("/login?google=failed")).contains("Google didn&#039;t work");
        assertThat(open("/login?google=cancelled")).contains("didn&#039;t finish");
        assertThat(open("/login?google=password")).contains("already has a ChatPal account");
    }
}
