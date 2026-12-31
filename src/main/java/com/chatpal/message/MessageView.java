package com.chatpal.message;

import java.time.Instant;

/** A message as sent to the browser. It names the sender, who may have left the conversation since. */
public record MessageView(long id, long conversationId, long seq, long senderId, String senderName, String content, Instant sentAt) {

    public static MessageView of(Message message) {
        return new MessageView(message.getId(), message.getConversation().getId(), message.getSeq(),
                message.getSender().getId(), message.getSender().getDisplayName(), message.getContent(), message.getSentAt());
    }
}
