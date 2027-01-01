package com.chatpal.common;

import java.time.Instant;

/** Something that just happened, as sent to open pages. The type tells the page how to read the data. */
public record ChatEvent(Type type, Object data) {

    public enum Type {
        MESSAGE,
        /** A message was edited or deleted. The data is the whole message. */
        MESSAGE_CHANGED,
        TYPING,
        READ,
        PRESENCE,
        /** A conversation is new to the user or has changed. The data is the whole conversation. */
        CONVERSATION,
        CONVERSATION_REMOVED,
        /** Someone has a new name or photo. */
        PROFILE,
        /** The user's contacts or blocks have changed. There is no data: the page loads everything again. */
        PEOPLE,
        /** The user has chosen another look for the whole app. */
        APPEARANCE,
        /** The answer to a page that asked whether its connection works. There is no data. */
        READY,
        /** Something the user sent was refused. */
        ERROR
    }

    public record Typing(long conversationId, long userId) {
    }

    public record Read(long conversationId, long userId, long lastReadSeq) {
    }

    public record Presence(long userId, boolean online, Instant lastSeenAt) {
    }

    public record Profile(long userId, String displayName, int photoVersion) {
    }

    public record ConversationRemoved(long conversationId) {
    }

    /** The client id is null when the refused message could not be read. */
    public record Refusal(String clientId, String detail) {
    }
}
