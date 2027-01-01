package com.chatpal.contact;

import com.chatpal.common.ApiException;
import com.chatpal.email.EmailPage;
import com.chatpal.email.MailNotSentException;
import com.chatpal.email.Mailer;
import com.chatpal.security.UseLimiter;
import com.chatpal.user.User;
import com.chatpal.user.UserRepository;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

/** Emails reports about people to whoever runs the site. They are not stored. */
@Service
public class ReportService {

    public enum Reason {
        SPAM("Spam"),
        ABUSE("Abuse or threats"),
        IMPERSONATION("Pretending to be someone else"),
        OTHER("Something else");

        private final String text;

        Reason(String text) {
            this.text = text;
        }
    }

    private static final int MAX_PER_PERSON = 5;
    /** Leaves most of the day's emails for the codes people need to sign up. */
    private static final int MAX_TOGETHER = 50;

    private final UserRepository users;
    private final Mailer mailer;
    private final String owner;
    private final UseLimiter perPerson;
    private final UseLimiter together;

    public ReportService(UserRepository users, Mailer mailer, @Value("${chatpal.mail.from}") String owner, Clock clock) {
        this.users = users;
        this.mailer = mailer;
        this.owner = owner;
        this.perPerson = new UseLimiter(clock, Duration.ofDays(1), MAX_PER_PERSON);
        this.together = new UseLimiter(clock, Duration.ofDays(1), MAX_TOGETHER);
    }

    public void report(long reporterId, long personId, Reason reason, String note) {
        if (reporterId == personId) {
            throw ApiException.badRequest("You can't report yourself.");
        }
        User reporter = find(reporterId);
        User person = find(personId);
        if (!perPerson.tryUse(reporterId) || !together.tryUse("all")) {
            throw ApiException.tooMany("No more reports can be sent today. Try again tomorrow.");
        }
        String html = EmailPage.of("Someone was reported", "<p><strong>Reported:</strong> " + describe(person) + "</p>"
                + "<p><strong>By:</strong> " + describe(reporter) + "</p>"
                + "<p><strong>Reason:</strong> " + reason.text + "</p>"
                + (note.isEmpty() ? "" : "<p><strong>Note:</strong><br>"
                        + HtmlUtils.htmlEscape(note).replace("\n", "<br>") + "</p>"));
        try {
            mailer.send(owner, "ChatPal report: " + person.getUsername(), html);
        } catch (MailNotSentException e) {
            throw ApiException.unavailable("Your report couldn't be sent. Try again later.");
        }
    }

    private User find(long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("That account no longer exists."));
    }

    private static String describe(User user) {
        return HtmlUtils.htmlEscape(user.getDisplayName()) + " (" + user.getUsername() + ", number " + user.getId() + ")";
    }
}
