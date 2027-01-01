package com.chatpal.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Writes emails to the log instead of sending them, so ChatPal runs on a developer's computer without an email service. */
class LogMailer implements Mailer {

    private static final Logger log = LoggerFactory.getLogger(LogMailer.class);

    @Override
    public void send(String to, String subject, String html) {
        log.info("Email to {}: {}\n{}", to, subject, html.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").strip());
    }
}
