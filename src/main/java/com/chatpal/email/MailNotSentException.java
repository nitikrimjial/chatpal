package com.chatpal.email;

public class MailNotSentException extends RuntimeException {

    public MailNotSentException(Throwable cause) {
        super("The email service did not accept an email", cause);
    }
}
