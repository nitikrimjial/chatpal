package com.chatpal.email;

public interface Mailer {

    /** @throws MailNotSentException if the email could not be handed over for delivery */
    void send(String to, String subject, String html);
}
