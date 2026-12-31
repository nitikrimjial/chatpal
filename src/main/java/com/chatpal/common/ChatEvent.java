package com.chatpal.common;

import java.time.Instant;

/** Something that just happened, as sent to open pages. The type tells the page how to read the data. */
public record ChatEvent(Type type, Object data) {

    public enum Type {
        MESSAGE,
        TYPING,
        READ,
        PRESENCE,
        /** A conversation is new to the user or has changed. The data is the whole conversation. */
        CONVERSATION,
        CONVERSATION_REMOVED,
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

    public record ConversationRemoved(long conversationId) {
    }

    /** The client id is null when the refused message could not be read. */
    public record Refusal(String clientId, String detail) {
    }
}
