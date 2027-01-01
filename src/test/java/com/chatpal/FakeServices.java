package com.chatpal;

import com.chatpal.email.MailDomains;
import com.chatpal.email.MailNotSentException;
import com.chatpal.email.Mailer;
import com.chatpal.security.LeakedPasswords;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Stands in for everything outside ChatPal, so tests send no email and need no internet. */
@TestConfiguration
public class FakeServices {

    public static final String LEAKED_PASSWORD = "iloveyou1234";
    public static final String UNKNOWN_DOMAIN = "no-such-domain.example";

    @Bean
    @Primary
    Inbox inbox() {
        return new Inbox();
    }

    @Bean
    @Primary
    MailDomains knownDomains() {
        return domain -> !domain.equals(UNKNOWN_DOMAIN);
    }

    @Bean
    @Primary
    LeakedPasswords oneLeakedPassword() {
        return LEAKED_PASSWORD::equals;
    }

    public record Email(String to, String subject, String html) {

        public String code() {
            Matcher code = Pattern.compile("\\b\\d{6}\\b").matcher(html);
            if (!code.find()) {
                throw new AssertionError("No code in: " + html);
            }
            return code.group();
        }

        public boolean hasCode() {
            return Pattern.compile("\\b\\d{6}\\b").matcher(html).find();
        }
    }

    public static class Inbox implements Mailer {

        private final BlockingQueue<Email> emails = new LinkedBlockingQueue<>();
        private volatile boolean broken;

        @Override
        public void send(String to, String subject, String html) {
            if (broken) {
                throw new MailNotSentException(null);
            }
            emails.add(new Email(to, subject, html));
        }

        /** The next email, waiting a little because some are sent in the background. */
        public Email next() throws InterruptedException {
            Email email = emails.poll(5, TimeUnit.SECONDS);
            if (email == null) {
                throw new AssertionError("No email arrived");
            }
            return email;
        }

        public boolean staysEmpty() throws InterruptedException {
            return emails.poll(300, TimeUnit.MILLISECONDS) == null;
        }

        public void breakDown() {
            broken = true;
        }

        public void reset() {
            emails.clear();
            broken = false;
        }
    }
}
