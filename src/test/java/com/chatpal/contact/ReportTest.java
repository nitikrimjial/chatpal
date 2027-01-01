package com.chatpal.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.ApiTest;
import com.chatpal.FakeServices;
import com.chatpal.FakeServices.Email;
import com.chatpal.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

@TestPropertySource(properties = {"BREVO_API_KEY=", "MAIL_FROM=owner@example.com"})
@Import(FakeServices.class)
class ReportTest extends ApiTest {

    @Autowired
    private FakeServices.Inbox inbox;

    private User asha;
    private User ravi;

    @BeforeEach
    void createPeople() {
        inbox.reset();
        asha = user("report_asha", "Asha <b>K</b>");
        ravi = user("report_ravi", "Ravi S");
    }

    @Test
    void isEmailedToWhoeverRunsTheSite() throws Exception {
        report(asha, ravi, "SPAM", "Sends <i>ads</i>\\nall day").andExpect(status().isNoContent());

        Email email = inbox.next();
        assertThat(email.to()).isEqualTo("owner@example.com");
        assertThat(email.subject()).isEqualTo("ChatPal report: report_ravi");
        assertThat(email.html()).contains("report_asha", "Asha &lt;b&gt;K&lt;/b&gt;", "report_ravi", "Spam",
                "Sends &lt;i&gt;ads&lt;/i&gt;<br>all day").doesNotContain("<b>K</b>", "<i>ads</i>");
    }

    @Test
    void canComeFromSomeoneWhoWasBlocked() throws Exception {
        as(ravi, put("/api/blocks/" + asha.getId())).andExpect(status().isNoContent());

        report(asha, ravi, "ABUSE", "").andExpect(status().isNoContent());
    }

    @Test
    void needsAReasonAndAnotherPerson() throws Exception {
        as(asha, post("/api/users/" + ravi.getId() + "/report"), "{}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Choose a reason"));
        report(asha, ravi, "NONSENSE", "").andExpect(status().isBadRequest());
        report(asha, ravi, "SPAM", "a".repeat(501)).andExpect(status().isBadRequest());
        report(asha, asha, "SPAM", "").andExpect(status().isBadRequest());
        as(asha, post("/api/users/0/report"), "{\"reason\": \"SPAM\"}").andExpect(status().isNotFound());
        assertThat(inbox.staysEmpty()).isTrue();
    }

    @Test
    void saysSoWhenItCouldNotBeSent() throws Exception {
        inbox.breakDown();

        report(asha, ravi, "SPAM", "").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Your report couldn't be sent. Try again later."));
    }

    @Test
    void isLimitedToFiveADayForEachPerson() throws Exception {
        for (int i = 0; i < 5; i++) {
            report(asha, ravi, "SPAM", "").andExpect(status().isNoContent());
        }

        report(asha, ravi, "SPAM", "").andExpect(status().isTooManyRequests());
        report(ravi, asha, "SPAM", "").andExpect(status().isNoContent());
    }

    private ResultActions report(User reporter, User person, String reason, String note) throws Exception {
        return as(reporter, post("/api/users/" + person.getId() + "/report"),
                "{\"reason\": \"%s\", \"note\": \"%s\"}".formatted(reason, note));
    }
}
