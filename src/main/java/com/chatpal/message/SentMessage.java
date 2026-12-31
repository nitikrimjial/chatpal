package com.chatpal.message;

/** A new message, with the id the sender's page gave it so that page can match it to what it already shows. */
public record SentMessage(MessageView message, String clientId) {
}
