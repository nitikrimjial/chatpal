package com.chatpal.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class EmailConfig {

    /** Codes must never end up in the live site's log, so there a missing key stops the start instead. */
    @Bean
    Mailer mailer(@Value("${chatpal.mail.brevo-key}") String key, @Value("${chatpal.mail.from}") String from,
            @Value("${chatpal.mail.log-without-key}") boolean logWithoutKey) {
        return key.isBlank() && logWithoutKey ? new LogMailer() : new BrevoMailer(BrevoMailer.ADDRESS, key, from);
    }

    @Bean
    MailDomains mailDomains() {
        return new DnsMailDomains();
    }
}
